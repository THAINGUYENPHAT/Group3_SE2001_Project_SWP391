<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<fmt:setLocale value="vi_VN"/>
<div class="dashboard-heading">
    <div><h1>Đối soát hoàn tiền #DH${refundCase.orderId}</h1><p class="dashboard-subtitle">Tra cứu thanh toán và căn cứ xử lý thủ công</p></div>
    <div class="d-flex gap-2 flex-wrap"><a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/staff/refunds">Về danh sách</a><c:if test="${sessionScope.loggedInUser.staff}"><a class="btn btn-outline-primary btn-sm" href="${pageContext.request.contextPath}/admin/orders/detail?id=${refundCase.orderId}">Xem đơn hàng</a></c:if></div>
</div>
<%@include file="/WEB-INF/refund/notice.jspf"%>
<div class="dashboard-kpis">
    <div class="dashboard-kpi"><div><div class="dashboard-kpi-label">Tổng tiền đơn</div><div class="dashboard-kpi-value money"><fmt:formatNumber value="${refundCase.totalAmount}" pattern="#,##0"/> đ</div></div></div>
    <div class="dashboard-kpi"><div><div class="dashboard-kpi-label">Thu online ghi nhận</div><div class="dashboard-kpi-value money"><fmt:formatNumber value="${refundCase.onlineCollected}" pattern="#,##0"/> đ</div></div></div>
    <div class="dashboard-kpi"><div><div class="dashboard-kpi-label">Giao dịch online thành công</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundCase.paymentCount}"/></div></div></div>
    <div class="dashboard-kpi"><div><div class="dashboard-kpi-label">Yêu cầu trả hàng được duyệt</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${refundCase.approvedReturns}"/></div></div></div>
</div>
<section class="dashboard-panel">
    <div class="dashboard-panel-heading"><h2>Thông tin đối soát</h2></div>
    <div class="dashboard-panel-body">
        <dl class="row mb-0">
            <dt class="col-sm-3">Khách hàng</dt><dd class="col-sm-9"><c:out value="${refundCase.customerName}" default="Khách hàng"/></dd>
            <dt class="col-sm-3">Điện thoại</dt><dd class="col-sm-9"><c:out value="${refundCase.phone}" default="—"/></dd>
            <dt class="col-sm-3">Ngày đặt</dt><dd class="col-sm-9"><fmt:formatDate value="${refundCase.createdAt}" pattern="dd/MM/yyyy HH:mm"/></dd>
            <dt class="col-sm-3">Trạng thái đơn</dt><dd class="col-sm-9"><c:out value="${empty statusLabels[refundCase.orderStatus] ? refundCase.orderStatus : statusLabels[refundCase.orderStatus]}"/></dd>
            <dt class="col-sm-3">Thanh toán trên đơn</dt><dd class="col-sm-9"><c:out value="${refundCase.paymentMethod}"/> · <c:out value="${refundCase.paymentStatus}"/></dd>
            <dt class="col-sm-3">Lý do cần kiểm tra</dt><dd class="col-sm-9">
                <c:if test="${refundCase.closed}"><div>Đơn đã hủy / hết hạn nhưng có giao dịch online thành công.</div></c:if>
                <c:if test="${refundCase.cod}"><div>Đơn đang dùng COD nhưng có giao dịch online thành công.</div></c:if>
                <c:if test="${refundCase.excess}"><div>Tổng giao dịch online thành công ghi nhận vượt tổng tiền đơn.</div></c:if>
                <c:if test="${refundCase.approvedReturns gt 0}"><div>Có yêu cầu trả hàng được duyệt; cần xác minh nhận hàng và chính sách hoàn.</div></c:if>
            </dd>
            <dt class="col-sm-3">Trạng thái hoàn tiền</dt><dd class="col-sm-9">Đối chiếu tại chi tiết yêu cầu trả hàng và chứng từ/cổng thanh toán.</dd>
        </dl>
    </div>
</section>
<section class="dashboard-panel" aria-labelledby="refund-payments-heading">
    <div class="dashboard-panel-heading"><h2 id="refund-payments-heading">Lịch sử thanh toán online</h2><span class="small text-muted">Tối đa 50 giao dịch gần nhất</span></div>
    <div class="dashboard-panel-body table-responsive"><table class="dashboard-table"><thead><tr><th>Mã giao dịch</th><th>Cổng thanh toán</th><th>Mã tại cổng</th><th class="text-end">Số tiền</th><th>Trạng thái giao dịch</th><th>Thời điểm hoàn tất</th></tr></thead><tbody>
    <c:forEach var="payment" items="${paymentTransactions}"><tr>
        <td><c:out value="${payment.code}"/></td><td><c:out value="${payment.method}"/></td><td><c:out value="${payment.providerCode}" default="—"/></td>
        <td class="money text-end"><fmt:formatNumber value="${payment.amount}" pattern="#,##0"/> đ</td>
        <td><span class="dashboard-pill ${payment.status eq 'SUCCESS' ? 'ok' : ''}"><c:out value="${payment.status}"/></span></td>
        <td><c:choose><c:when test="${not empty payment.completedAt}"><fmt:formatDate value="${payment.completedAt}" pattern="dd/MM/yyyy HH:mm"/></c:when><c:otherwise>—</c:otherwise></c:choose></td>
    </tr></c:forEach>
    <c:if test="${empty paymentTransactions}"><tr><td colspan="6" class="dashboard-empty">Không có giao dịch online được ghi nhận. Thanh toán COD không được lưu trong bảng giao dịch online này.</td></tr></c:if>
    </tbody></table></div>
</section>
<section class="dashboard-panel" aria-labelledby="refund-returns-heading">
    <div class="dashboard-panel-heading"><h2 id="refund-returns-heading">Yêu cầu trả hàng đã duyệt</h2></div>
    <div class="dashboard-panel-body table-responsive"><table class="dashboard-table"><thead><tr><th>Yêu cầu</th><th>Lý do</th><th>Ngày duyệt</th><c:if test="${sessionScope.loggedInUser.staff}"><th>Thao tác</th></c:if></tr></thead><tbody>
    <c:forEach var="returnRequest" items="${approvedReturns}"><tr><td>#TH${returnRequest.id}</td><td><c:out value="${returnRequest.reason}"/></td><td><fmt:formatDate value="${returnRequest.reviewedAt}" pattern="dd/MM/yyyy HH:mm"/></td><c:if test="${sessionScope.loggedInUser.staff}"><td><a class="btn btn-outline-primary btn-sm text-nowrap" href="${pageContext.request.contextPath}/staff/return-exchange?view=detail&amp;id=${returnRequest.id}">Xem yêu cầu</a></td></c:if></tr></c:forEach>
    <c:if test="${empty approvedReturns}"><tr><td colspan="${sessionScope.loggedInUser.staff ? 4 : 3}" class="dashboard-empty">Không có yêu cầu trả hàng đã duyệt.</td></tr></c:if>
    </tbody></table><p class="small text-muted mt-3 mb-0">Phê duyệt yêu cầu trả hàng không đồng nghĩa đã nhận hàng hoặc đã hoàn tiền.</p></div>
</section>
<%@include file="/WEB-INF/include/footer.jsp"%>
