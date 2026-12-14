package controller;

import com.google.gson.JsonObject;
import dao.PaymentDAO;
import payment.PaymentGateway;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(name = "PaymentCallbackServlet",
        urlPatterns = {"/payment/vnpay/ipn", "/payment/vnpay/return"})
public class PaymentCallbackServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(PaymentCallbackServlet.class.getName());
    private static final Map<String, String> MESSAGES = Map.of(
            "00", "Confirm Success", "01", "Order not found", "02", "Already confirmed",
            "04", "Invalid amount", "97", "Invalid signature", "99", "Unknown error");

    private final PaymentDAO payments;

    public PaymentCallbackServlet() {
        this(new PaymentDAO());
    }

    PaymentCallbackServlet(PaymentDAO payments) {
        this.payments = payments;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");

        String path = request.getServletPath();
        if ("/payment/vnpay/return".equals(path)) {
            showReturnResult(request, response);
        } else if ("/payment/vnpay/ipn".equals(path)) {
            String code;
            try {
                code = processIpn(verifiedParams(request));
            } catch (SQLException | RuntimeException ex) {
                LOGGER.log(Level.WARNING, "Không xử lý được VNPay IPN.", ex);
                code = "99";
            }
            JsonObject body = new JsonObject();
            body.addProperty("RspCode", code);
            body.addProperty("Message", MESSAGES.getOrDefault(code, "Unknown error"));
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(body.toString());
        } else {
            response.setHeader("Allow", "GET");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    /** BR-12: Reject duplicate parameters and verify the merchant and signature for both URLs. */
    private Map<String, String> verifiedParams(HttpServletRequest request) {
        Map<String, String> params = new HashMap<>();
        for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
            String[] values = entry.getValue();
            if (values == null || values.length != 1 || values[0] == null) {
                return Map.of();
            }
            params.put(entry.getKey(), values[0]);
        }
        return PaymentGateway.verifyVnp(params) ? params : Map.of();
    }

    private boolean reportedSuccess(Map<String, String> params) {
        return "00".equals(params.get("vnp_ResponseCode"))
                && "00".equals(params.get("vnp_TransactionStatus"));
    }

    /**
     * Processes a verified server notification. PaymentDAO compares the amount with the
     * order and checks non-success results through QueryDR before marking a failure.
     */
    private String processIpn(Map<String, String> params) throws SQLException {
        if (params.isEmpty()) {
            return "97";
        }
        String ref = params.get("vnp_TxnRef");
        if (ref == null || ref.isBlank() || ref.length() > 100) {
            return "01";
        }
        String raw = params.get("vnp_Amount");
        if (raw == null || !raw.matches("[0-9]{1,20}")) {
            return "04";
        }
        BigDecimal amount = new BigDecimal(raw).movePointLeft(2);
        if (amount.signum() <= 0) {
            return "04";
        }

        String code = params.get("vnp_ResponseCode");
        String status = params.get("vnp_TransactionStatus");
        if (code == null || !code.matches("[0-9]{2}") || status == null || !status.matches("[0-9]{2}")) {
            return "99";
        }

        return payments.settle("VNPAY", ref, amount, params.get("vnp_TransactionNo"),
                code, reportedSuccess(params));
    }

    /** Displays the browser return without settling a payment or declaring the order paid. */
    private void showReturnResult(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        boolean reported = false;
        String message = "Chưa xác minh được kết quả thanh toán. Vui lòng kiểm tra trong Đơn mua.";
        try {
            Map<String, String> params = verifiedParams(request);
            reported = reportedSuccess(params);
            if (reported) {
                message = "VNPay báo giao dịch thành công. Vui lòng chờ hệ thống xác nhận trong Đơn mua.";
            } else if ("02".equals(params.get("vnp_TransactionStatus"))
                    && params.getOrDefault("vnp_ResponseCode", "").matches("(?!00)[0-9]{2}")) {
                message = "Giao dịch thất bại. Hãy kiểm tra đơn và thử lại nếu vẫn còn thời gian.";
            }
        } catch (IllegalArgumentException ex) {
            LOGGER.warning("Không xác minh được kết quả VNPay trả về.");
        }

        request.setAttribute("paymentSuccess", false);
        request.setAttribute("paymentReportedSuccess", reported);
        request.setAttribute("paymentResultMessage", message);
        request.getRequestDispatcher("/WEB-INF/checkout/payment-result.jsp").forward(request, response);
    }
}
