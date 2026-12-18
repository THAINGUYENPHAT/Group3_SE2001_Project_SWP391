<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="staff-dashboard"/>
<c:set var="orderTitle" value="Staff Dashboard"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<fmt:setLocale value="vi_VN"/>
<div class="dashboard-heading">
    <div><h1>Staff Dashboard</h1><p class="dashboard-subtitle">Công việc cần xử lý</p></div>
</div>
<div class="dashboard-kpis staff-workload">
    <a class="dashboard-kpi" href="${pageContext.request.contextPath}/staff/dashboard?status=PENDING_CONFIRMATION"><span class="dashboard-kpi-icon"><i class="bi bi-cart3" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Chờ xác nhận</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${pendingOrders}"/></div></div></a>
    <a class="dashboard-kpi" href="${pageContext.request.contextPath}/staff/dashboard?status=CANCEL_REQUEST"><span class="dashboard-kpi-icon warning"><i class="bi bi-x-circle" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Yêu cầu hủy</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${pendingCancelOrders}"/></div></div></a>
    <a class="dashboard-kpi" href="#pending-returns"><span class="dashboard-kpi-icon"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Trả hàng chờ xử lý</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${pendingReturnRequests}"/></div></div></a>
    <a class="dashboard-kpi" href="${pageContext.request.contextPath}/admin/orders"><span class="dashboard-kpi-icon"><i class="bi bi-truck" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đang giao</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${shippingOrders}"/></div></div></a>
    <a class="dashboard-kpi" href="${pageContext.request.contextPath}/staff/refunds"><span class="dashboard-kpi-icon"><i class="bi bi-cash-coin" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đối soát hoàn tiền</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundCaseCount}"/></div></div></a>
</div>
<section class="dashboard-panel" aria-labelledby="work-orders-heading">
    <div class="dashboard-panel-heading">
        <h2 id="work-orders-heading">Đơn hàng cần xử lý</h2>
        <div class="d-flex gap-2 flex-wrap">
            <form action="${pageContext.request.contextPath}/staff/dashboard" method="get" class="d-flex gap-2">
                <label for="work-status" class="visually-hidden">Lọc đơn hàng cần xử lý</label>
                <select id="work-status" name="status" class="form-select form-select-sm">
                    <option value="ALL" ${selectedStatus eq 'ALL' ? 'selected' : ''}>Tất cả công việc</option>
                    <option value="PENDING_CONFIRMATION" ${selectedStatus eq 'PENDING_CONFIRMATION' ? 'selected' : ''}>Chờ xác nhận</option>
                    <option value="CANCEL_REQUEST" ${selectedStatus eq 'CANCEL_REQUEST' ? 'selected' : ''}>Yêu cầu hủy</option>
                </select>
                <button type="submit" class="btn btn-outline-primary btn-sm">Lọc</button>
            </form>
            <a class="btn btn-primary btn-sm" href="${pageContext.request.contextPath}/admin/orders">Quản lý đơn hàng</a>
        </div>
    </div>
    <div class="dashboard-panel-body table-responsive">
        <table class="dashboard-table">
            <thead><tr><th>Mã đơn</th><th>Khách hàng</th><th>Thanh toán</th><th>Tổng tiền</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
            <tbody>
            <c:forEach var="item" items="${workOrders}">
                <tr>
                    <td><a class="record-link" href="${pageContext.request.contextPath}/admin/orders/detail?id=${item.orderId}">#DH${item.orderId}</a></td>
                    <td><c:out value="${item.customerName}"/></td>
                    <td><c:out value="${item.paymentMethod}"/><c:if test="${item.paymentStatus eq 'PAID'}"><div class="text-success small">Đã thanh toán</div></c:if></td>
                    <td class="money"><fmt:formatNumber value="${item.totalAmount}" pattern="#,##0"/> đ</td>
                    <td><span class="dashboard-pill ${item.cancelPending ? 'warning' : ''}"><c:out value="${item.cancelPending ? 'Yêu cầu hủy' : statusLabels[item.orderStatus]}"/></span></td>
                    <td class="text-end"><a class="btn btn-outline-primary btn-sm text-nowrap management-action" href="${pageContext.request.contextPath}/admin/orders/detail?id=${item.orderId}" title="Chi tiết" aria-label="Chi tiết"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Chi tiết</span></a></td>
                </tr>
            </c:forEach>
            <c:if test="${empty workOrders}"><tr><td colspan="6" class="dashboard-empty">Không có đơn hàng cần xử lý theo bộ lọc này.</td></tr></c:if>
            </tbody>
        </table>
        <p class="small text-muted mt-3 mb-0">Hiển thị tối đa 8 đơn, ưu tiên yêu cầu hủy và đơn chờ lâu nhất. Mở chi tiết để xử lý theo nghiệp vụ.</p>
    </div>
</section>
<section class="dashboard-panel" id="pending-returns" aria-labelledby="returns-heading">
    <div class="dashboard-panel-heading"><h2 id="returns-heading">Yêu cầu trả hàng chờ xử lý</h2><a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/staff/return-exchange">Quản lý yêu cầu trả hàng</a></div>
    <div class="dashboard-panel-body table-responsive">
        <table class="dashboard-table">
            <thead><tr><th>Mã yêu cầu</th><th>Mã đơn</th><th>Lý do trả hàng</th><th>Trạng thái</th><th class="text-end">Thao tác</th></tr></thead>
            <tbody>
            <c:forEach var="item" items="${returnRequests}">
                <tr>
                    <td><a class="record-link" href="${pageContext.request.contextPath}/staff/return-exchange?view=detail&amp;id=${item.requestId}">#TH${item.requestId}</a></td>
                    <td><a class="record-link" href="${pageContext.request.contextPath}/admin/orders/detail?id=${item.orderId}">#DH${item.orderId}</a></td>
                    <td class="dashboard-return-reason"><c:out value="${item.reason}" default="Xem chi tiết yêu cầu"/></td>
                    <td><span class="dashboard-pill low">Chờ xử lý</span></td>
                    <td class="text-end"><a class="btn btn-outline-primary btn-sm text-nowrap management-action" href="${pageContext.request.contextPath}/staff/return-exchange?view=detail&amp;id=${item.requestId}" title="Xem yêu cầu" aria-label="Xem yêu cầu"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Xem yêu cầu</span></a></td>
                </tr>
            </c:forEach>
            <c:if test="${empty returnRequests}"><tr><td colspan="5" class="dashboard-empty">Không có yêu cầu trả hàng chờ xử lý.</td></tr></c:if>
            </tbody>
        </table>
    </div>
</section>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
