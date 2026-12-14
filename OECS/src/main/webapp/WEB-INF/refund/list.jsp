<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<fmt:setLocale value="vi_VN"/>
<div class="dashboard-heading"><div><h1>Hoàn tiền</h1><p class="dashboard-subtitle">Danh sách đối soát dành cho Staff và Admin</p></div></div>
<%@include file="/WEB-INF/refund/notice.jspf"%>
<div class="dashboard-kpis">
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-cash-coin" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đơn cần đối soát</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundSummary.total}"/></div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon warning"><i class="bi bi-x-circle" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Hủy / hết hạn có thu online</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundSummary.closed}"/></div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Có trả hàng được duyệt</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundSummary.returns}"/></div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-receipt" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Thu online vượt tổng đơn</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundSummary.excess}"/></div></div></div>
</div>
<p class="small text-muted">Thống kê toàn danh sách; một đơn có thể thuộc nhiều nhóm. Yêu cầu trả hàng được duyệt vẫn cần xác minh đã nhận và kiểm tra hàng.</p>
<section class="dashboard-panel" aria-labelledby="refund-list-heading">
    <div class="dashboard-panel-heading">
        <h2 id="refund-list-heading">Hồ sơ đối soát</h2>
        <form method="get" action="${pageContext.request.contextPath}/staff/refunds" class="dashboard-filter">
            <div><label for="refund-keyword">Mã đơn / khách hàng</label><input type="search" id="refund-keyword" name="keyword" class="form-control form-control-sm" maxlength="100" value="<c:out value='${keyword}'/>" placeholder="Tìm kiếm"></div>
            <div><label for="refund-reason">Lý do đối soát</label><select id="refund-reason" name="reason" class="form-select form-select-sm">
                <option value="ALL" ${reasonFilter eq 'ALL' ? 'selected' : ''}>Tất cả lý do</option>
                <option value="CLOSED" ${reasonFilter eq 'CLOSED' ? 'selected' : ''}>Hủy / hết hạn có thu online</option>
                <option value="RETURN" ${reasonFilter eq 'RETURN' ? 'selected' : ''}>Trả hàng đã duyệt</option>
                <option value="COD" ${reasonFilter eq 'COD' ? 'selected' : ''}>Đơn COD có thu online</option>
                <option value="EXCESS" ${reasonFilter eq 'EXCESS' ? 'selected' : ''}>Thu online vượt tổng đơn</option>
            </select></div>
            <button class="btn btn-primary btn-sm" type="submit">Lọc</button>
            <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/staff/refunds">Đặt lại</a>
        </form>
    </div>
    <div class="dashboard-panel-body table-responsive">
        <table class="dashboard-table"><thead><tr><th>Đơn hàng</th><th>Khách hàng</th><th>Trạng thái đơn</th><th class="text-end">Thu online ghi nhận</th><th>Lý do đối soát</th><th class="text-end">Thao tác</th></tr></thead><tbody>
        <c:forEach var="item" items="${refundCases}">
            <tr>
                <td><a class="record-link" href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;orderId=${item.orderId}">#DH${item.orderId}</a><div class="small text-muted"><c:out value="${item.paymentMethod}"/></div></td>
                <td><c:out value="${item.customerName}" default="Khách hàng"/></td>
                <td><c:out value="${empty statusLabels[item.orderStatus] ? item.orderStatus : statusLabels[item.orderStatus]}"/></td>
                <td class="money text-end"><fmt:formatNumber value="${item.onlineCollected}" pattern="#,##0"/> đ</td>
                <td>
                    <c:if test="${item.closed}"><div class="refund-reason">Đơn hủy / hết hạn có thu online</div></c:if>
                    <c:if test="${item.approvedReturns gt 0}"><div class="refund-reason">Trả hàng đã duyệt — cần xác minh nhận hàng</div></c:if>
                    <c:if test="${item.cod}"><div class="refund-reason">Đơn COD có giao dịch online thành công</div></c:if>
                    <c:if test="${item.excess}"><div class="refund-reason">Thu online ghi nhận vượt tổng đơn</div></c:if>
                </td>
                <td class="text-end"><a class="btn btn-outline-primary btn-sm text-nowrap" href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;orderId=${item.orderId}">Chi tiết</a></td>
            </tr>
        </c:forEach>
        <c:if test="${empty refundCases}"><tr><td colspan="6" class="dashboard-empty">Không có hồ sơ phù hợp bộ lọc.</td></tr></c:if>
        </tbody></table>
        <div class="d-flex justify-content-between align-items-center gap-2 flex-wrap mt-3">
            <span class="small text-muted"><fmt:formatNumber value="${totalCases}"/> hồ sơ · Trang ${currentPage}/${totalPages}</span>
            <div class="d-flex gap-2">
                <c:if test="${currentPage gt 1}"><c:url var="previousRefundPage" value="/staff/refunds"><c:param name="keyword" value="${keyword}"/><c:param name="reason" value="${reasonFilter}"/><c:param name="page" value="${currentPage - 1}"/></c:url><a class="btn btn-outline-secondary btn-sm" href="<c:out value='${previousRefundPage}'/>">Trang trước</a></c:if>
                <c:if test="${currentPage lt totalPages}"><c:url var="nextRefundPage" value="/staff/refunds"><c:param name="keyword" value="${keyword}"/><c:param name="reason" value="${reasonFilter}"/><c:param name="page" value="${currentPage + 1}"/></c:url><a class="btn btn-outline-secondary btn-sm" href="<c:out value='${nextRefundPage}'/>">Trang sau</a></c:if>
            </div>
        </div>
    </div>
</section>
<%@include file="/WEB-INF/include/footer.jsp"%>
