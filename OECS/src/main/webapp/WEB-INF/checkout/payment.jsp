<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<jsp:useBean id="paymentClock" class="java.util.Date" scope="page"/>
<c:set var="remainingMs" value="${empty order.paymentExpiresAt ? 0 : order.paymentExpiresAt.time - paymentClock.time}"/>
<!doctype html>
<html lang="vi">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Thanh toán đơn hàng #${order.orderId} · OECS</title>
    <link rel="stylesheet" href="${ctx}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css">
    <link rel="stylesheet" href="${ctx}/assets/css/checkout.css">
    <link rel="stylesheet" href="${ctx}/assets/css/payment.css?v=3">
    <script type="module" src="${ctx}/assets/js/navigation.js?v=3"></script>
</head>
<body>
<span hidden data-order-page="payment" data-layout="checkout" data-account="${sessionScope.loggedInUser.accountId}"></span>
<%@ include file="checkout-header.jspf" %>
<main class="payment-page">
    <section class="retry-card" aria-labelledby="order-title">
        <div class="row">
            <h1 id="order-title"><i class="bi bi-bag" aria-hidden="true"></i>Đơn hàng #${order.orderId}</h1>
            <span class="payment-status">Chờ thanh toán</span>
        </div>
        <div class="payment-total">
            Tổng thanh toán
            <strong><fmt:formatNumber value="${payableAmount}" maxFractionDigits="0"/> ₫</strong>
        </div>

        <%-- UC-10 / BR-51: Countdown to the original payment deadline. --%>
        <div class="payment-timer">
            <span id="timer-label"><i class="bi bi-clock" aria-hidden="true"></i> Thời gian còn lại</span>
            <strong id="payment-expiry" role="timer" aria-labelledby="timer-label"
                    data-remaining-ms="${remainingMs}">--:--</strong>
        </div>
        <noscript>Hạn thanh toán <fmt:formatDate value="${order.paymentExpiresAt}" pattern="HH:mm:ss · dd/MM/yyyy" timeZone="Asia/Ho_Chi_Minh"/></noscript>
        <p id="payment-expired-message" role="status" ${remainingMs > 0 ? 'hidden' : ''}>
            Đã hết thời gian thanh toán. Hãy kiểm tra trạng thái đơn hàng.
        </p>
        <c:if test="${not empty sessionScope.paymentError}">
            <p class="payment-warning" role="alert"><c:out value="${sessionScope.paymentError}"/></p>
            <c:remove var="paymentError" scope="session"/>
        </c:if>
        <c:if test="${not paymentAvailable and remainingMs > 0}">
            <p class="payment-warning" role="status">VNPay tạm thời không khả dụng.</p>
        </c:if>

        <%-- BR-52: Retry Payment, Switch to COD or Cancel Order via PaymentServlet.doPost. --%>
        <%-- UC-10: PaymentServlet.doPost handles pay, cod and cancel. --%>
        <form id="payment-form" method="post" action="${ctx}/payment/action">
            <input type="hidden" name="id" value="${order.orderId}">
            <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.paymentCsrf}'/>">
            <button id="payment-pay-button" class="primary" type="submit" name="action" value="pay"
                    ${not paymentAvailable or remainingMs <= 0 ? 'disabled' : ''}>
                Thanh toán qua VNPay <i class="bi bi-arrow-right" aria-hidden="true"></i>
            </button>
            <button id="payment-cod-button" type="submit" name="action" value="cod"
                    ${remainingMs <= 0 ? 'disabled' : ''}>
                <i class="bi bi-truck" aria-hidden="true"></i> Chuyển sang COD
            </button>
            <p class="payment-hint">Nếu đã bị trừ tiền, hãy kiểm tra trạng thái đơn và chờ xác nhận trước khi thử lại.</p>
            <div class="row payment-links">
                <a href="${ctx}/my-orders/detail?id=${order.orderId}">Xem chi tiết đơn <i class="bi bi-arrow-up-right" aria-hidden="true"></i></a>
                <button class="danger" type="submit" name="action" value="cancel">Hủy đơn hàng</button>
            </div>
        </form>
    </section>
</main>
</body>
</html>
