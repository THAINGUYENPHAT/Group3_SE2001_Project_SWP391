package controller;

import com.google.gson.JsonObject;
import dao.PaymentDAO;
import payment.PaymentGateway;
import model.Customer;
import jakarta.servlet.http.HttpSession;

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

    /**
     * UC-10 (FR-05) separates the browser return from the server IPN that can settle a payment.
     */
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

    /**
     * UC-10 (FR-05) rejects repeated parameters and verifies the merchant and signature
     * before reading the result.
     */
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
     * UC-10 (FR-05) validates the signed reference, amount and result codes. PaymentDAO
     * checks the saved transaction and handles duplicate notifications.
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
                code, reportedSuccess(params), params.get("vnp_PayDate"));
    }

    /**
     * UC-10 (BR-02, FR-05) shows success only for an owned payment already verified by IPN or
     * QueryDR. The browser return cannot turn a pending attempt into success or failure.
     */
    private void showReturnResult(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String result = "UNKNOWN";
        String message = "Chưa xác minh được kết quả thanh toán. Vui lòng kiểm tra trong Đơn mua.";
        HttpSession session = request.getSession(false);
        Object user = session == null ? null : session.getAttribute("loggedInUser");
        try {
            Map<String, String> params = verifiedParams(request);
            String raw = params.getOrDefault("vnp_Amount", "");
            String ref = params.getOrDefault("vnp_TxnRef", "");
            if (user instanceof Customer && !ref.isBlank() && ref.length() <= 100 && raw.matches("[0-9]{1,18}")) {
                result = payments.findPaymentResult(((Customer) user).getAccountId(), ref,
                        params.get("vnp_TransactionNo"), new BigDecimal(raw).movePointLeft(2));
            }
            if ("SUCCESS".equals(result)) {
                message = "Đã xác nhận thanh toán VNPay. Bạn có thể theo dõi đơn trong Đơn mua.";
            } else if ("REVIEW".equals(result) || (reportedSuccess(params)
                    && ("EXPIRED".equals(result) || "CANCELLED".equals(result)))) {
                result = "REVIEW";
                message = "Giao dịch cần đối soát. Vui lòng kiểm tra đơn hàng và không thanh toán lại.";
            } else if ("FAILED".equals(result)) {
                message = "Giao dịch thất bại. Hãy kiểm tra đơn và thử lại nếu vẫn còn thời gian.";
            } else if ("PENDING".equals(result)) {
                message = "Hệ thống đang xác minh giao dịch với VNPay. Vui lòng không thanh toán lại trong lúc chờ.";
            }
        } catch (SQLException | IllegalArgumentException ex) {
            LOGGER.log(Level.WARNING, "Cannot verify VNPay return", ex);
        }

        request.setAttribute("paymentSuccess", "SUCCESS".equals(result));
        request.setAttribute("paymentReportedSuccess", "PENDING".equals(result) || "REVIEW".equals(result));
        request.setAttribute("paymentResultMessage", message);
        request.getRequestDispatcher("/WEB-INF/checkout/payment-result.jsp").forward(request, response);
    }
}
