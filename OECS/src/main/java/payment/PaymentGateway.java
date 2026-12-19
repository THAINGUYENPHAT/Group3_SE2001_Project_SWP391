package payment;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class PaymentGateway {

    private static final Logger LOGGER = Logger.getLogger(PaymentGateway.class.getName());
    private static final long QUERY_INTERVAL_NANOS = Duration.ofMinutes(5).toNanos();
    private static final Map<String, Long> QUERY_TIMES = new LinkedHashMap<>();

    private static final String SANDBOX = "https://sandbox.vnpayment.vn";
    private static final String PAY_URL = SANDBOX + "/paymentv2/vpcpay.html";
    private static final URI QUERY_URL =
            URI.create(SANDBOX + "/merchant_webapi/api/transaction");

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter VN_TIME =
            DateTimeFormatter.ofPattern("uuuuMMddHHmmss", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    private static final Gson GSON = new Gson();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private static final Map<String, String> UNKNOWN = Map.of("status", "UNKNOWN");

    // QueryDR response fields in VNPay checksum order.
    private static final String[] RESPONSE_FIELDS = {
        "vnp_ResponseId", "vnp_Command", "vnp_ResponseCode", "vnp_Message",
        "vnp_TmnCode", "vnp_TxnRef", "vnp_Amount", "vnp_BankCode",
        "vnp_PayDate", "vnp_TransactionNo", "vnp_TransactionType",
        "vnp_TransactionStatus", "vnp_OrderInfo",
        "vnp_PromotionCode", "vnp_PromotionAmount"
    };

    private PaymentGateway() {
    }

    public static String config(String key) {
        String value = System.getProperty(key, System.getenv(key));
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Chưa cấu hình " + key);
        }
        return value.trim();
    }

    public static void requireConfigured(String method) {
        if ("COD".equals(method)) {
            return;
        }
        if (!"VNPAY".equals(method)) {
            throw new IllegalArgumentException("Phương thức thanh toán không hợp lệ.");
        }

        URI base = URI.create(config("PAYMENT_BASE_URL"));
        if (!"https".equals(base.getScheme()) || base.getHost() == null
                || base.getQuery() != null || base.getFragment() != null) {
            throw new IllegalArgumentException(
                    "PAYMENT_BASE_URL phải là HTTPS, có context path và không có query.");
        }

        config("VNPAY_TMN_CODE");
        config("VNPAY_HASH_SECRET");
    }

    public static boolean available(String method) {
        try {
            requireConfigured(method);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static String hmac(String algorithm, String secret, String data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm));
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte b : hash) {
                result.append(String.format("%02x", b & 255));
            }
            return result.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Không tạo được chữ ký thanh toán.", ex);
        }
    }

    private static String sign(String data) {
        return hmac("HmacSHA512", config("VNPAY_HASH_SECRET"), data);
    }

    public static boolean equalSignature(String expected, String actual) {
        return expected != null && actual != null
                && MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.US_ASCII),
                        actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    public static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public static String vnpCanonical(Map<String, String> params) {
        StringJoiner result = new StringJoiner("&");
        new TreeMap<>(params).forEach((key, value) -> {
            if (key.startsWith("vnp_")
                    && !key.equals("vnp_SecureHash")
                    && !key.equals("vnp_SecureHashType")
                    && value != null && !value.isEmpty()) {
                result.add(encode(key) + "=" + encode(value));
            }
        });
        return result.toString();
    }

    private static String base() {
        return config("PAYMENT_BASE_URL").replaceAll("/+$", "");
    }

    public static BigDecimal roundVnd(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP);
    }

    /**
     * UC-10 (FR-05): Convert the signed VNPay payment time from Vietnam time to UTC.
     * A missing or invalid timestamp must not be replaced with the callback arrival time.
     */
    public static Instant paymentTime(String payDate) {
        if (payDate == null || !payDate.matches("[0-9]{14}")) {
            return null;
        }
        try {
            return LocalDateTime.parse(payDate, VN_TIME).atZone(VN_ZONE).toInstant();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /**
     * Creates a signed VNPay Sandbox payment URL.
     * BR-14: Use the remaining time from the original order deadline.
     */
    public static String create(String method, String ref, BigDecimal amount,
            long remainingSeconds, String ip) {

        if ("COD".equals(method)) {
            throw new IllegalArgumentException("COD không dùng cổng thanh toán.");
        }
        requireConfigured(method);

        long dong = amount.longValueExact();
        if (dong <= 0 || remainingSeconds <= 0) {
            throw new IllegalArgumentException("Đơn đã hết hạn hoặc số tiền không hợp lệ.");
        }

        ZonedDateTime now = ZonedDateTime.now(VN_ZONE);
        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "pay");
        params.put("vnp_TmnCode", config("VNPAY_TMN_CODE"));
        params.put("vnp_Amount", Long.toString(Math.multiplyExact(dong, 100)));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", ref);
        params.put("vnp_OrderInfo", "Thanh toan OECS " + ref);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_IpAddr", ip);
        params.put("vnp_ReturnUrl", base() + "/payment/vnpay/return");
        params.put("vnp_CreateDate", now.format(VN_TIME));
        params.put("vnp_ExpireDate", now.plusSeconds(remainingSeconds).format(VN_TIME));

        String query = vnpCanonical(params);
        return PAY_URL + "?" + query + "&vnp_SecureHash=" + sign(query);
    }

    /**
     * UC-10 (FR-05) verifies the merchant and signature of a payment URL, IPN or browser return.
     * QueryDR uses a separate checksum format.
     */
    public static boolean verifyVnp(Map<String, String> params) {
        return params != null
                && config("VNPAY_TMN_CODE").equals(params.get("vnp_TmnCode"))
                && equalSignature(sign(vnpCanonical(params)), params.get("vnp_SecureHash"));
    }

    /**
     * UC-10: Share VNPay's five-minute QueryDR window between IPN and expiry checks.
     * Each payment reference has its own window. Signed success IPNs bypass this check.
     */
    private static synchronized boolean beginInquiry(String ref) {
        long now = System.nanoTime();
        // Entries are inserted in time order. Remove only expired entries.
        var times = QUERY_TIMES.values().iterator();
        while (times.hasNext()) {
            if (now - times.next() < QUERY_INTERVAL_NANOS) {
                break;
            }
            times.remove();
        }
        return QUERY_TIMES.putIfAbsent(ref, now) == null;
    }

    /**
     * Queries one payment attempt without changing the order or inventory.
     * FR-06: An inconclusive result must block automatic cancellation.
     *
     * @param ref transaction_code from PAYMENT_TRANSACTION
     * @param amount expected transaction amount in VND
     * @param payUrl signed pay_url stored for this attempt
     * @return status PAID, FAILED or UNKNOWN, plus transactionNo and payDate when paid
     * @throws InterruptedException if the worker is stopped
     */
    public static Map<String, String> queryTransaction(
            String ref, BigDecimal amount, String payUrl) throws InterruptedException {

        if (ref == null || ref.isBlank() || amount == null
                || amount.signum() <= 0 || payUrl == null || payUrl.isBlank()) {
            return UNKNOWN;
        }

        try {
            Map<String, String> params = buildQueryRequest(ref, amount, payUrl);
            HttpRequest request = HttpRequest.newBuilder(QUERY_URL)
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(params)))
                    .build();

            if (!beginInquiry(ref)) {
                return UNKNOWN;
            }
            HttpResponse<String> response = CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() != 200 || response.body().isBlank()) {
                LOGGER.log(Level.WARNING, "VNPay QueryDR returned no usable body (HTTP {0})",
                        response.statusCode());
                return UNKNOWN;
            }

            Map<String, String> data = GSON.fromJson(response.body(),
                    TypeToken.getParameterized(Map.class, String.class, String.class).getType());

            Map<String, String> result = verifyQueryResponse(data, ref, amount);
            if ("UNKNOWN".equals(result.get("status"))) {
                String code = data == null ? null : data.get("vnp_ResponseCode");
                LOGGER.log(Level.WARNING, "VNPay QueryDR inconclusive for {0}, response code {1}",
                        new Object[]{ref, code != null && code.matches("[0-9]{2}") ? code : "invalid"});
            }
            return result;
        } catch (IOException | JsonParseException | IllegalArgumentException ex) {
            // Do not log signed URLs, credentials or the gateway response body.
            LOGGER.log(Level.WARNING, "VNPay QueryDR could not verify the result ({0})",
                    ex.getClass().getSimpleName());
            return UNKNOWN;
        }
    }

    /**
     * Builds a signed QueryDR request for the original payment attempt.
     * The transaction date comes from the verified payment URL.
     */
    private static Map<String, String> buildQueryRequest(
            String ref, BigDecimal amount, String payUrl) throws IOException {

        Map<String, String> original = extractPaymentParameters(payUrl);
        String date = original.get("vnp_CreateDate");

        if (!"pay".equals(original.get("vnp_Command"))
                || !ref.equals(original.get("vnp_TxnRef"))
                || !matchesAmount(original.get("vnp_Amount"), amount)
                || date == null || !date.matches("[0-9]{14}")
                || !verifyVnp(original)) {
            throw new IOException("Thông tin thanh toán gốc không hợp lệ.");
        }

        String ip = System.getProperty("VNPAY_QUERY_IP", System.getenv("VNPAY_QUERY_IP"));
        if (ip == null || ip.isBlank()) {
            ip = InetAddress.getLocalHost().getHostAddress();
        }

        // Keep insertion order for the QueryDR request signature.
        Map<String, String> params = new LinkedHashMap<>();
        params.put("vnp_RequestId", UUID.randomUUID().toString().replace("-", ""));
        params.put("vnp_Version", "2.1.0");
        params.put("vnp_Command", "querydr");
        params.put("vnp_TmnCode", config("VNPAY_TMN_CODE"));
        params.put("vnp_TxnRef", ref);
        params.put("vnp_TransactionDate", date);
        params.put("vnp_CreateDate", ZonedDateTime.now(VN_ZONE).format(VN_TIME));
        params.put("vnp_IpAddr", ip.trim());
        params.put("vnp_OrderInfo", "Truy van giao dich " + ref);
        params.put("vnp_SecureHash", sign(String.join("|", params.values())));
        return params;
    }

    private static Map<String, String> extractPaymentParameters(String payUrl)
            throws IOException {
        if (!payUrl.startsWith(PAY_URL + "?")) {
            throw new IOException("URL VNPay không hợp lệ.");
        }

        Map<String, String> params = new HashMap<>();
        String query = URI.create(payUrl).getRawQuery();
        for (String entry : query.split("&")) {
            String[] pair = entry.split("=", 2);
            if (pair.length != 2) {
                throw new IOException("Tham số VNPay không hợp lệ.");
            }
            String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
            String value = URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            if (params.putIfAbsent(key, value) != null) {
                throw new IOException("Tham số VNPay bị trùng.");
            }
        }
        return params;
    }

    /**
     * UC-10 (FR-05, FR-06) verifies the signed QueryDR response against the stored attempt. A
     * successful inquiry alone does not prove payment.
     */
    private static Map<String, String> verifyQueryResponse(
            Map<String, String> data, String ref, BigDecimal amount) {

        if (data == null || !"querydr".equals(data.get("vnp_Command"))
                || !"00".equals(data.get("vnp_ResponseCode"))
                || !"01".equals(data.get("vnp_TransactionType"))
                || !config("VNPAY_TMN_CODE").equals(data.get("vnp_TmnCode"))
                || !ref.equals(data.get("vnp_TxnRef"))
                || !matchesAmount(data.get("vnp_Amount"), amount)) {
            return UNKNOWN;
        }

        StringJoiner fields = new StringJoiner("|");
        for (String field : RESPONSE_FIELDS) {
            String value = data.get(field);
            fields.add(value == null ? "" : value);
        }
        if (!equalSignature(sign(fields.toString()), data.get("vnp_SecureHash"))) {
            return UNKNOWN;
        }

        String status = data.get("vnp_TransactionStatus");
        String number = data.get("vnp_TransactionNo");
        if ("00".equals(status) && number != null
                && number.matches("[0-9]{1,15}") && !number.matches("0+")) {
            return Map.of("status", "PAID", "transactionNo", number,
                    "payDate", data.getOrDefault("vnp_PayDate", ""));
        }
        if ("02".equals(status)) {
            return Map.of("status", "FAILED");
        }
        return UNKNOWN;
    }

    private static boolean matchesAmount(String raw, BigDecimal amount) {
        return raw != null && raw.matches("[0-9]{1,20}")
                && new BigDecimal(raw).movePointLeft(2).compareTo(amount) == 0;
    }
}
