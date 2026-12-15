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
    .return-detail-page .return-status { color: #24558a; background: #edf6ff; padding: 5px 10px; border-radius: 8px; font-size: .85rem; }
    .return-detail-page .note { white-space: pre-wrap; overflow-wrap: anywhere; }
    .return-detail-page .return-line { border-top: 1px solid #edf1f5; padding: 14px 0; }
    .return-detail-page .return-line:last-child { padding-bottom: 0; }
</style>
<section class="return-detail-page container py-4" aria-labelledby="return-detail-title">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
            <h1 id="return-detail-title" class="h3 fw-bold mb-1">Yêu cầu trả hàng #${r.requestId}</h1>
            <div class="text-muted">Gửi lúc <fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy HH:mm"/></div>
        </div>
        <a class="btn btn-outline-primary" href="${ctx}/return-exchange?view=list"><i class="bi bi-arrow-left me-1"></i> Danh sách yêu cầu</a>
    </div>
    <section class="return-card">
        <h2 class="h5 fw-bold mb-3">Thông tin yêu cầu</h2>
        <p>Đơn hàng: <a href="<c:out value='${orderUrl}'/>">#${r.orderId}</a></p>
        <p>Quyết định của cửa hàng: <span class="return-status"><c:out value="${returnLabels[r.requestStatus]}" default="Đang xác minh"/></span></p>
        <h3 class="h6 fw-bold">Lý do trả hàng</h3>
        <div class="note mb-3"><c:out value="${r.reason}"/></div>
        <c:if test="${not empty r.reviewedAt}">
            <p class="small text-muted">Xử lý lúc: <fmt:formatDate value="${r.reviewedAt}" pattern="dd/MM/yyyy HH:mm"/></p>
        </c:if>
        <c:if test="${not empty r.staffNote}">
            <h3 class="h6 fw-bold">Ghi chú của nhân viên</h3>
            <div class="note"><c:out value="${r.staffNote}"/></div>
        </c:if>
    </section>
    <section class="return-card">
        <h2 class="h5 fw-bold mb-3">Sản phẩm yêu cầu trả</h2>
        <c:forEach var="line" items="${r.items}">
            <article class="return-line">
                <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
                    <div><strong><c:out value="${line.productName}"/></strong><div class="small text-muted">Số lượng: ${line.quantity}</div></div>
                    <span class="return-status"><c:choose><c:when test="${line.itemStatus eq 'REFUND_DONE' and line.refundStatus ne 'SUCCESS'}">Đang xác minh hoàn tiền</c:when><c:otherwise><c:out value="${returnLabels[line.itemStatus]}" default="Đang xác minh"/></c:otherwise></c:choose></span>
                </div>
                <c:if test="${not empty line.updatedAt}"><div class="small text-muted mt-2">Cập nhật: <fmt:formatDate value="${line.updatedAt}" pattern="dd/MM/yyyy HH:mm"/></div></c:if>
                <c:if test="${line.refundStatus eq 'SUCCESS' and line.refundAmount ne null}">
                    <div class="mt-2 text-success fw-bold">Đã hoàn: <fmt:formatNumber value="${line.refundAmount}" pattern="#,##0"/> ₫</div>
                </c:if>
            </article>
        </c:forEach>
    </section>
    <a class="btn btn-outline-secondary" href="<c:out value='${orderUrl}'/>">Xem đơn hàng gốc</a>
</section>
<%@include file="/WEB-INF/include/order-footer.jspf" %>
