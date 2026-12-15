<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="paymentLabels" value="${{'PAID':'Đã thanh toán','UNPAID':'Chưa thanh toán','PENDING':'Chờ thanh toán',
    'FAILED':'Thất bại','CANCELLED':'Đã hủy','EXPIRED':'Hết hạn','REFUNDED':'Đã hoàn tiền'}}"/>
<link rel="stylesheet" href="${ctx}/assets/css/admin-orders.css">

<%-- UC-16.1: Filter the staff order list without leaving the page. --%>
<section class="staff-orders" id="orderList">
    <div class="so-heading">
        <h1>Quản lý đơn hàng</h1>
        <span class="so-muted"><i class="bi bi-sort-down" aria-hidden="true"></i> Mới nhất trước</span>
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
                    <tr data-id="${order.orderId}" data-recipient="<c:out value='${order.recipientName}'/>"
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
<script>
(() => {
    const byId = id => document.getElementById(id);
    const search = byId('orderSearch'), status = byId('orderStatus'), review = byId('orderReview');
    const rows = Array.from(document.querySelectorAll('#orderList tbody tr'));
    const pageSize = 10;
    let page = 0;

    function filterOrders() {
        const term = search.value.trim().toLocaleLowerCase('vi').replace(/^#/, '');
        let count = 0;
        const start = page * pageSize;
        for (const row of rows) {
            const data = row.dataset;
            const matches = (data.id.includes(term) || data.recipient.toLocaleLowerCase('vi').includes(term))
                && (!status.value || status.value === data.status)
                && (!review.value || data[review.value] === 'true');
            row.hidden = !matches || count < start || count >= start + pageSize;
            if (matches) count++;
        }
        byId('orderCount').textContent = count ? (start + 1) + '–' + Math.min(start + pageSize, count) + ' / ' + count + ' đơn' : '0 đơn';
        byId('noOrders').hidden = count > 0;
        byId('prevPage').disabled = page === 0;
        byId('nextPage').disabled = start + pageSize >= count;
    }

    for (const field of [search, status, review]) {
        field.addEventListener('input', () => { page = 0; filterOrders(); });
    }
    byId('resetFilters').onclick = () => {
        search.value = status.value = review.value = '';
        page = 0;
        filterOrders();
        search.focus();
    };
    byId('prevPage').onclick = () => { page--; filterOrders(); };
    byId('nextPage').onclick = () => { page++; filterOrders(); };
    filterOrders();
})();
</script>
<%@include file="/WEB-INF/include/footer.jsp"%>
