<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="staff-orders"/>
<c:set var="orderTitle" value="Quản lý đơn hàng"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="paymentLabels" value="${{'PAID':'Đã thanh toán','UNPAID':'Chưa thanh toán','PENDING':'Chờ thanh toán',
    'FAILED':'Thất bại','CANCELLED':'Đã hủy','EXPIRED':'Hết hạn','REFUNDED':'Đã hoàn tiền'}}"/>
<link rel="stylesheet" href="${ctx}/assets/css/admin-orders.css">

<%-- UC-16.1: Filter the staff order list without leaving the page. --%>
<section class="staff-orders" id="orderList">
    <div class="so-heading">
        <div><h1>Quản lý đơn hàng</h1><p class="so-description">Theo dõi đơn hàng, thanh toán và các yêu cầu cần xử lý.</p></div>
        <span class="so-muted"><i class="bi bi-sort-down" aria-hidden="true"></i> Mới nhất trước</span>
    </div>
    <c:set var="pendingOrderCount" value="${0}"/>
    <c:forEach items="${orders}" var="summaryOrder">
        <c:if test="${summaryOrder.orderStatus eq 'PENDING_CONFIRMATION' or summaryOrder.orderStatus eq 'PENDING'}">
            <c:set var="pendingOrderCount" value="${pendingOrderCount + 1}"/>
        </c:if>
    </c:forEach>
    <div class="row g-3 mb-4" aria-label="Tổng quan đơn hàng">
        <div class="col-12 col-md-4">
            <div class="stat-card h-100">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Tổng đơn hàng</span>
                    <span class="badge bg-primary-subtle text-primary rounded-pill"><i class="bi bi-receipt" aria-hidden="true"></i></span>
                </div>
                <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                    <span class="fs-3 fw-bold text-dark">${fn:length(orders)}</span>
                    <span class="text-muted fs-7">Đơn hàng trong hệ thống</span>
                </div>
            </div>
        </div>
        <div class="col-12 col-md-4">
            <div class="stat-card h-100">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Chờ xác nhận</span>
                    <span class="badge bg-success-subtle text-success rounded-pill"><i class="bi bi-clock-history" aria-hidden="true"></i></span>
                </div>
                <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                    <span class="fs-3 fw-bold text-dark">${pendingOrderCount}</span>
                    <span class="text-success fs-7">Đơn hàng</span>
                </div>
            </div>
        </div>
        <div class="col-12 col-md-4">
            <div class="stat-card h-100">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Quản lý</span>
                    <span class="badge bg-info-subtle text-info rounded-pill"><i class="bi bi-shield-lock" aria-hidden="true"></i></span>
                </div>
                <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                    <span class="fs-3 fw-bold text-dark">${sessionScope.loggedInUser.admin ? 'Admin' : 'Staff'}</span>
                    <span class="text-muted fs-7">${sessionScope.loggedInUser.admin ? 'Chỉ xem thông tin' : 'Xử lý đơn hàng'}</span>
                </div>
            </div>
        </div>
    </div>
    <div class="so-panel">
        <div class="so-filters">
            <label class="so-search">
                <i class="bi bi-search" aria-hidden="true"></i>
                <input class="form-control" type="search" id="orderSearch" aria-label="Tìm mã đơn hoặc người nhận"
                       placeholder="Tìm mã đơn, người nhận…">
            </label>
            <select class="form-select" id="orderStatus" aria-label="Trạng thái đơn hàng">
                <option value="">Tất cả trạng thái</option>
                <c:forEach items="${statusLabels}" var="label">
                    <option value="${label.key}"><c:out value="${label.value}"/></option>
                </c:forEach>
            </select>
            <select class="form-select" id="orderReview" aria-label="Yêu cầu xử lý">
                <option value="">Tất cả yêu cầu</option>
                <option value="cancel">Chờ duyệt hủy</option>
                <option value="payment">Cần đối soát</option>
            </select>
            <button type="button" class="btn btn-light" id="resetFilters">Xóa lọc</button>
        </div>
        <table class="so-table so-list">
            <thead>
                <tr><th>Đơn hàng</th><th>Người nhận</th><th>Trạng thái</th>
                    <th>Thanh toán</th><th class="text-end">Tổng tiền</th><th class="text-end">Thao tác</th></tr>
            </thead>
            <tbody>
                <c:forEach var="order" items="${orders}">
                    <c:set var="state" value="${order.orderStatus eq 'PENDING' ? 'PENDING_CONFIRMATION' : order.orderStatus}"/>
                    <c:set var="pending" value="${order.cancelRequestStatus eq 'PENDING'}"/>
                    <c:set var="detailUrl" value="${ctx}/admin/orders/detail?id=${order.orderId}"/>
                    <tr data-order-state="${order.orderId}|<c:out value='${state}'/>|<c:out value='${order.paymentStatus}'/>|${pending}" data-id="${order.orderId}" data-recipient="<c:out value='${order.recipientName}'/>"
                        data-status="<c:out value='${state}'/>" data-payment="${order.needsPaymentReview}" data-cancel="${pending}">
                        <td>
                            <a href="${detailUrl}">#${order.orderId}</a>
                            <small><fmt:formatDate value="${order.createdAt}" pattern="dd/MM/yyyy · HH:mm"/></small>
                        </td>
                        <td>
                            <strong><c:out value="${order.recipientName}" default="Chưa cập nhật"/></strong>
                            <small>Tài khoản #${order.accountId}</small>
                        </td>
                        <td>
                            <span class="so-status" data-state="<c:out value='${state}'/>"><c:out value="${statusLabels[state]}" default="${state}"/></span>
                            <c:if test="${pending}"><small class="so-alert">Chờ duyệt hủy</small></c:if>
                        </td>
                        <td>
                            <c:out value="${paymentLabels[order.paymentStatus]}" default="${order.paymentStatus}"/>
                            <c:if test="${order.needsPaymentReview}"><small class="so-alert">Cần đối soát</small></c:if>
                        </td>
                        <td class="text-end">
                            <strong><fmt:formatNumber value="${order.totalAmount}" maxFractionDigits="0"/> ₫</strong>
                            <small>Phí giao <fmt:formatNumber value="${order.shippingFee}" maxFractionDigits="0"/> ₫</small>
                        </td>
                        <td class="text-end"><a class="so-open" href="${detailUrl}" title="Chi tiết" aria-label="Xem chi tiết đơn #${order.orderId}"><i class="bi bi-eye" aria-hidden="true"></i></a></td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
        <p class="text-center p-4" id="noOrders" hidden>Không có đơn hàng phù hợp.</p>
        <div class="so-pager">
            <span id="orderCount" aria-live="polite"></span>
            <button type="button" class="btn btn-light" id="prevPage">Trước</button>
            <button type="button" class="btn btn-light" id="nextPage">Sau</button>
        </div>
    </div>
</section>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
