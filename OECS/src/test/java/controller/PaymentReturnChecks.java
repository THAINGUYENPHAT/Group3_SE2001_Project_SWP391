package controller;

import com.google.gson.JsonParser;
import dao.PaymentDAO;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import payment.PaymentGateway;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/** Offline checks for VNPay browser returns and IPNs. Run as a Java main after test-compile. */
public final class PaymentReturnChecks {

    public static void main(String[] args) throws Exception {
        System.setProperty("VNPAY_TMN_CODE", "test-merchant");
        System.setProperty("VNPAY_HASH_SECRET", "test-secret");

        Map<String, String> vnp = new HashMap<>();
        vnp.put("vnp_TmnCode", "test-merchant");
        vnp.put("vnp_TxnRef", "OECS-test");
        vnp.put("vnp_Amount", "10000000");
        vnp.put("vnp_TransactionNo", "123456");
        vnp.put("vnp_ResponseCode", "00");
        vnp.put("vnp_TransactionStatus", "00");
        signVnp(vnp);
        check(vnp, true, false);
        check(vnp, false, true);
        checkIpn(vnp, "00", true, false);
        checkIpn(vnp, "97", null, true);

        vnp.put("vnp_ResponseCode", "24");
        signVnp(vnp);
        check(vnp, false, false);
        checkIpn(vnp, "99", false, false);
        vnp.put("vnp_ResponseCode", "00"); // Tamper with a signed cancellation.
        check(vnp, false, false);
        checkIpn(vnp, "97", null, false);

        vnp.put("vnp_TransactionStatus", "02");
        signVnp(vnp);
        check(vnp, false, false);
        checkIpn(vnp, "99", false, false);
        check(new HashMap<>(), false, false);

        vnp.put("vnp_TransactionStatus", "01");
        signVnp(vnp);
        checkIpn(vnp, "99", false, false);
        vnp.remove("vnp_TransactionStatus");
        signVnp(vnp);
        checkIpn(vnp, "99", null, false);
        vnp.put("vnp_TransactionStatus", "00");
        vnp.put("vnp_Amount", "0");
        signVnp(vnp);
        checkIpn(vnp, "04", null, false);
        vnp.put("vnp_Amount", "10000000");
        vnp.remove("vnp_TxnRef");
        signVnp(vnp);
        checkIpn(vnp, "01", null, false);

        vnp.put("vnp_TxnRef", "OECS-test");
        signVnp(vnp);
        System.clearProperty("VNPAY_HASH_SECRET");
        check(vnp, false, false);
        System.out.println("Passed 7 VNPay return checks and 9 IPN checks.");
    }

    private static void signVnp(Map<String, String> params) {
        params.put("vnp_SecureHash", PaymentGateway.hmac("HmacSHA512", "test-secret",
                PaymentGateway.vnpCanonical(params)));
    }

    private static HttpServletRequest request(Map<String, String> params, boolean duplicate,
            String path, Map<String, Object> attributes) {
        Map<String, String[]> query = new HashMap<>();
        params.forEach((key, value) -> query.put(key, new String[]{value}));
        if (duplicate) query.put("vnp_ResponseCode", new String[]{"00", "24"});
        ClassLoader loader = PaymentReturnChecks.class.getClassLoader();
        return (HttpServletRequest) Proxy.newProxyInstance(loader, new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getServletPath": return path;
                        case "getParameterMap": return query;
                        case "setAttribute": attributes.put((String) args[0], args[1]); return null;
                        case "getRequestDispatcher":
                            if (!"/WEB-INF/checkout/payment-result.jsp".equals(args[0])) {
                                throw new AssertionError("Wrong result view");
                            }
                            return Proxy.newProxyInstance(loader, new Class<?>[]{RequestDispatcher.class},
                                    (p, m, a) -> { attributes.put("forwarded", true); return null; });
                        default: throw new AssertionError("Unexpected request call: " + method.getName());
                    }
                });
    }

    private static HttpServletResponse response(StringWriter output) {
        return (HttpServletResponse) Proxy.newProxyInstance(PaymentReturnChecks.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setHeader": return null;
                        case "setContentType": return null;
                        case "getWriter": return new PrintWriter(output);
                        default: throw new AssertionError("Unexpected response call: " + method.getName());
                    }
                });
    }

    private static void check(Map<String, String> params, boolean expected, boolean duplicate)
            throws Exception {
        Map<String, Object> attrs = new HashMap<>();
        PaymentDAO dao = new PaymentDAO(() -> {
            throw new AssertionError("The browser return must never access payment storage");
        });
        new PaymentCallbackServlet(dao).doGet(request(params, duplicate, "/payment/vnpay/return", attrs),
                response(new StringWriter()));
        if (!Boolean.TRUE.equals(attrs.get("forwarded"))
                || !Boolean.FALSE.equals(attrs.get("paymentSuccess"))
                || !Boolean.valueOf(expected).equals(attrs.get("paymentReportedSuccess"))) {
            throw new AssertionError("Incorrect browser return result");
        }
    }

    // A null expected flag means the callback must be rejected before settlement.
    private static void checkIpn(Map<String, String> params, String expectedCode,
            Boolean expectedSuccess, boolean duplicate) throws Exception {
        int[] calls = {0};
        PaymentDAO dao = new PaymentDAO() {
            @Override
            public String settle(String method, String ref, BigDecimal amount, String providerId,
                    String code, boolean success) {
                calls[0]++;
                if (!Boolean.valueOf(success).equals(expectedSuccess) || !"VNPAY".equals(method)
                        || !"OECS-test".equals(ref) || !"123456".equals(providerId)
                        || !params.get("vnp_ResponseCode").equals(code)
                        || amount.compareTo(new BigDecimal("100000")) != 0) {
                    throw new AssertionError("Unexpected IPN settlement");
                }
                return success ? "00" : "99";
            }
        };

        StringWriter output = new StringWriter();
        new PaymentCallbackServlet(dao).doGet(request(params, duplicate, "/payment/vnpay/ipn",
                new HashMap<>()), response(output));
        String code = JsonParser.parseString(output.toString()).getAsJsonObject().get("RspCode").getAsString();
        if (!expectedCode.equals(code) || calls[0] != (expectedSuccess == null ? 0 : 1)) {
            throw new AssertionError("Unexpected IPN response: " + output);
        }
    }
}
