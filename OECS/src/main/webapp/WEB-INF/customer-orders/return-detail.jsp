<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="return-detail"/>
<c:set var="orderTitle" value="Chi tiết yêu cầu trả hàng"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="r" value="${returnRequest}"/>
<c:url var="orderUrl" value="/my-orders/detail"><c:param name="id" value="${r.orderId}"/></c:url>
<style>
    .return-detail-page { max-width: 960px; color: #10213b; }
    .return-detail-page .return-card { background: #fff; border: 1px solid #dfe7f1; border-radius: 14px; padding: 20px; margin-bottom: 16px; }

    .return-request-card { border: 1px solid #dfe7f1; border-radius: 12px; padding: 18px; margin-top: 16px; }
    .return-reason { background: #f5f8fc; border-radius: 8px; padding: 12px; white-space: pre-wrap; overflow-wrap: anywhere; }
    .return-device { border-top: 1px solid #e5eaf1; padding: 12px 0; }
    .return-device:first-child { border-top: 0; }
    .return-device-code { display: block; color: #526784; font-size: 13px; overflow-wrap: anywhere; }
    .return-chip { display: inline-block; color: #24558a; background: #edf6ff; padding: 4px 9px; border-radius: 7px; font-size: 12px; font-weight: 600; }
    .return-chip-wait { background: #fff7df; color: #946200; }
    .return-chip-ok { background: #e4f8ec; color: #187744; }
    .return-chip-fail { background: #ffebeb; color: #b42318; }
    .return-money { padding: 14px; background: #f5f8fc; border: 1px solid #e2e8f0; border-radius: 10px; font-size: 14px; }
    .return-total { color: #205be7; font-size: 18px; text-align: right; }

</style>
<section class="return-detail-page container py-4" aria-labelledby="return-detail-title">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
            <h1 id="return-detail-title" class="h3 fw-bold mb-1">Yêu cầu trả hàng #${r.requestId}</h1>
            <div class="text-muted">Gửi lúc <fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy · HH:mm"/></div>
        </div>
    </div>
    <section class="return-card">
        <div class="d-flex justify-content-between align-items-center flex-wrap gap-2 mb-3"><h2 class="h5 fw-bold mb-0">Thông tin yêu cầu</h2><span class="return-chip ${r.requestStatus eq 'APPROVED' ? 'return-chip-ok' : (r.requestStatus eq 'REJECTED' ? 'return-chip-fail' : 'return-chip-wait')}"><c:choose><c:when test="${r.requestStatus eq 'APPROVED'}">Đã chấp nhận</c:when><c:when test="${r.requestStatus eq 'CANCELLED'}">Đã hủy</c:when><c:when test="${r.requestStatus eq 'REJECTED'}">Đã từ chối</c:when><c:when test="${r.requestStatus eq 'PENDING'}">Chờ duyệt</c:when><c:otherwise>Đang xác minh</c:otherwise></c:choose></span></div>
        <p>Đơn hàng: <a href="<c:out value='${orderUrl}'/>">#${r.orderId}</a></p>
        <div class="return-reason"><strong>Lý do trả hàng:</strong> <c:out value="${r.reason}"/></div>
        <c:if test="${not empty r.reviewedAt}"><div class="small text-muted mt-2">Xử lý lúc: <fmt:formatDate value="${r.reviewedAt}" pattern="dd/MM/yyyy HH:mm"/></div></c:if>
        <c:if test="${not empty r.staffNote}"><div class="return-reason mt-3"><strong>Ghi chú của cửa hàng:</strong> <c:out value="${r.staffNote}"/></div></c:if>
        <c:if test="${param.cancelled eq '1'}"><div class="alert alert-success mt-3">Đã hủy yêu cầu trả hàng.</div></c:if>
        <c:if test="${r.requestStatus eq 'PENDING'}">
            <c:url var="cancelUrl" value="/return-exchange"/>
            <form method="post" action="<c:out value='${cancelUrl}'/>" class="mt-3"
                  onsubmit="return OECSDialog.confirmSubmit(event, 'Bạn muốn hủy yêu cầu trả hàng này?', {title: 'Hủy yêu cầu trả hàng', confirmText: 'Hủy yêu cầu'});">
                <input type="hidden" name="action" value="cancel"/>
                <input type="hidden" name="requestId" value="<c:out value='${r.requestId}'/>"/>
                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.returnCsrfToken}'/>"/>
                <button type="submit" class="btn btn-outline-danger">Hủy yêu cầu trả hàng</button>
            </form>
        </c:if>
        <c:if test="${r.requestStatus eq 'PENDING'}"><p class="small text-muted mt-3 mb-0">Cửa hàng đang xem xét yêu cầu. Vui lòng chờ hướng dẫn gửi trả sản phẩm.</p></c:if>
    </section>
    <section class="return-card">
        <h2 class="h5 fw-bold mb-3">Sản phẩm yêu cầu trả</h2>
        <div>
            <c:forEach var="line" items="${r.items}">
                <article class="return-device">
    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
        <div>
            <strong><c:out value="${line.productName}"/> × <c:out value="${line.quantity}"/></strong>
            <c:if test="${not empty line.skuCode}"><span class="return-device-code">Mã định danh: <c:out value="${line.skuCode}"/></span></c:if>
        </div>
        <div class="text-end">
            <c:if test="${line.purchaseGross ne null}"><div class="fw-bold mb-1"><fmt:formatNumber value="${line.purchaseGross}" pattern="#,##0"/> ₫</div></c:if>
            <span class="return-chip ${line.refundStatus eq 'SUCCESS' ? 'return-chip-ok' : (line.refundStatus eq 'FAILED' or line.itemStatus eq 'QC_FAILED' or line.itemStatus eq 'REJECTED' ? 'return-chip-fail' : 'return-chip-wait')}"><c:out value="${line.displayStatus}" default="Đang xác minh"/></span>
        </div>
    </div>
    <c:if test="${line.itemStatus eq 'QC_FAILED'}">
        <p class="small mt-2"><c:choose>
            <c:when test="${line.delivery.status eq 'DELIVERED'}">Đã giao lại sản phẩm.</c:when>
            <c:when test="${line.delivery.status eq 'IN_TRANSIT'}">Đang gửi lại sản phẩm.</c:when>
            <c:when test="${line.delivery.status eq 'CONTACT_WAIT'}">Cửa hàng đang chờ liên hệ để thống nhất cách nhận hàng.</c:when>
            <c:when test="${line.delivery.status eq 'PICKUP_WAIT'}">Chờ bạn nhận hàng tại cửa hàng.</c:when>
            <c:when test="${line.delivery.status eq 'FAILED'}">Giao lại chưa thành công. Cửa hàng sẽ liên hệ.</c:when>
            <c:otherwise>Chờ cửa hàng gửi lại sản phẩm.</c:otherwise>
        </c:choose></p>
    </c:if>
    <c:if test="${not empty line.updatedAt}"><div class="small text-muted mt-1">Cập nhật: <fmt:formatDate value="${line.updatedAt}" pattern="dd/MM/yyyy HH:mm"/></div></c:if>
    <c:if test="${line.allocatedRefundAmount ne null}"><div class="small mt-2 ${line.refundStatus eq 'SUCCESS' ? 'text-success' : 'text-secondary'}"><strong>${line.refundStatus eq 'SUCCESS' ? 'Đã hoàn:' : 'Khoản hoàn đã ghi nhận:'}</strong> <fmt:formatNumber value="${line.allocatedRefundAmount}" pattern="#,##0"/> ₫</div></c:if>
</article>
            </c:forEach>
        </div>
    </section>
    <section class="return-card">
        <h2 class="h5 fw-bold mb-0">Trả hàng và hoàn tiền</h2>
        <div class="return-money mt-3">
    <c:if test="${r.purchaseGross ne null}">
        <div class="d-flex justify-content-between gap-2 mb-2"><span>Giá trị hàng yêu cầu trả</span><strong><fmt:formatNumber value="${r.purchaseGross}" pattern="#,##0"/> ₫</strong></div>
    </c:if>
    <c:if test="${r.hasPendingEstimate}">
        <div class="d-flex justify-content-between align-items-center gap-2 mb-2"><strong>Tổng tiền hoàn dự kiến</strong><strong class="return-total"><c:choose><c:when test="${r.estimatedRefundTotal ne null}"><fmt:formatNumber value="${r.estimatedRefundTotal}" pattern="#,##0"/> ₫</c:when><c:otherwise>Đang xác minh</c:otherwise></c:choose></strong></div>
        <div class="small text-muted mb-2">Bao gồm khoản đã ghi nhận (nếu có), sau khi phân bổ giảm giá và phí giao hàng đủ điều kiện hoàn. Số tiền có thể thay đổi theo kết quả kiểm tra và các yêu cầu trả khác.</div>
    </c:if>
    <c:if test="${r.hasRefundRecord}">
    <div class="d-flex justify-content-between gap-2 mb-2"><span>Đã ghi nhận hoàn, chưa hoàn thành</span><strong><fmt:formatNumber value="${r.unpaidAllocatedTotal}" pattern="#,##0"/> ₫</strong></div>
    <div class="d-flex justify-content-between gap-2"><span>Đã hoàn thành công</span><strong class="text-success"><fmt:formatNumber value="${r.paidRefundTotal}" pattern="#,##0"/> ₫</strong></div>
    </c:if>

</div>
    </section>
    <a class="btn btn-outline-secondary" href="<c:out value='${orderUrl}'/>">Xem đơn hàng gốc</a>
</section>
<%@include file="/WEB-INF/include/order-footer.jspf" %>
