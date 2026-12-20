<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="staff-orders"/>
<c:set var="orderTitle" value="Quản lý đơn hàng"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<div class="management-screen">
<div class="management-list-page">
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="paymentLabels" value="${{'PAID':'Đã thanh toán','UNPAID':'Chưa thanh toán','PENDING':'Chờ thanh toán',
    'FAILED':'Thất bại','CANCELLED':'Đã hủy','EXPIRED':'Hết hạn','REFUNDED':'Đã hoàn tiền'}}"/>
<link rel="stylesheet" href="${ctx}/assets/css/admin-orders.css">

<%-- UC-16.1: Filter the staff order list without leaving the page. --%>
<section class="staff-orders" id="orderList">
    <div class="so-heading management-page-heading">
        <div><h1>Quản lý đơn hàng</h1><p class="so-description">Theo dõi đơn hàng, thanh toán và các yêu cầu cần xử lý.</p></div>
    </div>
    <c:set var="pendingOrderCount" value="${0}"/>
    <c:forEach items="${orders}" var="summaryOrder">
        <c:if test="${summaryOrder.orderStatus eq 'PENDING_CONFIRMATION' or summaryOrder.orderStatus eq 'PENDING'}">
            <c:set var="pendingOrderCount" value="${pendingOrderCount + 1}"/>
        </c:if>
    </c:forEach>
    <div class="row g-3 mb-4 management-summary" aria-label="Tổng quan đơn hàng">
        <div class="col-4">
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
        <div class="col-4">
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

    </div>
    <div class="so-panel">
        <div class="so-filters management-filters" role="search"><label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input class="form-control" type="search" id="orderSearch" aria-label="Tìm mã đơn hoặc người nhận"
                       placeholder="Tìm mã đơn, người nhận…"></span></label><label class="management-filter-field"><span>Trạng thái</span><select data-status-rows="#orderList tbody tr[data-status]" class="form-select" id="orderStatus" aria-label="Trạng thái đơn hàng">
                <option value="">Tất cả trạng thái</option>
                <c:forEach items="${statusLabels}" var="label">
                    <c:if test="${label.key ne 'DELIVERED'}"><option value="${label.key}"><c:out value="${label.value}"/></option></c:if>
                </c:forEach>
                <option value="cancel-request" data-filter-keep>Chờ duyệt hủy</option>
            </select></label><div class="management-filter-actions"><button type="button" class="btn btn-primary management-filter-apply" data-filter-apply><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><button type="button" class="btn btn-outline-secondary management-filter-reset" id="resetFilters"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</button></div></div>
        <table class="so-table so-list">
            <thead>
                <tr><th>Đơn hàng</th><th>Người nhận</th><th>Trạng thái</th>
                    <th>Thanh toán</th><th class="text-end">Tổng tiền</th><th class="text-end">Thao tác</th></tr>
            </thead>
            <tbody>
                <c:forEach var="order" items="${orders}">
                    <c:set var="state" value="${order.orderStatus eq 'PENDING' ? 'PENDING_CONFIRMATION' : (order.orderStatus eq 'DELIVERED' ? 'COMPLETED' : order.orderStatus)}"/>
                    <c:set var="pending" value="${order.cancelRequestStatus eq 'PENDING'}"/>
                    <c:set var="detailUrl" value="${ctx}/admin/orders/detail?id=${order.orderId}"/>
                    <tr data-order-state="${order.orderId}|<c:out value='${state}'/>|<c:out value='${order.paymentStatus}'/>|${pending}" data-id="${order.orderId}" data-recipient="<c:out value='${order.recipientName}'/>"
                        data-status="<c:out value='${state}'/>" data-cancel="${pending}">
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
                        </td>
                        <td class="text-end">
                            <strong><fmt:formatNumber value="${order.totalAmount}" maxFractionDigits="0"/> ₫</strong>
                            <small>Phí giao <c:choose><c:when test="${order.shippingFee eq 0}">Miễn phí</c:when><c:otherwise><fmt:formatNumber value="${order.shippingFee}" maxFractionDigits="0"/> ₫</c:otherwise></c:choose></small>
                        </td>
                        <td class="text-end"><a class="so-open management-action" href="${detailUrl}" title="Chi tiết" aria-label="Xem chi tiết đơn #${order.orderId}"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Chi tiết</span></a></td>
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

</div>

</div>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
