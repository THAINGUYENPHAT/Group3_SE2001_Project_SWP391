<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="returns"/>
<c:set var="orderTitle" value="Yêu cầu trả hàng"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<style>
    .my-returns { max-width: 1100px; color: #10213b; }
    .my-returns .return-card { background: #fff; border: 1px solid #dfe7f1; border-radius: 14px; padding: 20px; margin-bottom: 14px; }
    .my-returns .return-line { border-top: 1px solid #edf1f5; padding: 10px 0; }
    .my-returns .return-line:last-child { padding-bottom: 0; }
    .my-returns .return-status { color: #24558a; background: #edf6ff; padding: 5px 10px; border-radius: 8px; font-size: .85rem; }
    .my-returns .sku { overflow-wrap: anywhere; }
</style>
<section class="my-returns container py-4" aria-labelledby="return-list-title">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
            <h1 id="return-list-title" class="h3 fw-bold mb-1">Yêu cầu trả hàng của tôi</h1>
            <p class="text-muted mb-0">Theo dõi quyết định và tiến độ xử lý từng SKU trong tất cả đơn hàng.</p>
        </div>
        <a class="btn btn-outline-primary" href="${ctx}/my-orders"><i class="bi bi-arrow-left me-1"></i> Đơn hàng của tôi</a>
    </div>
    <c:choose>
        <c:when test="${empty returnRequests}">
            <div class="return-card text-center py-5">
                <i class="bi bi-inbox display-5 text-secondary" aria-hidden="true"></i>
                <h2 class="h5 mt-3">Chưa có yêu cầu trả hàng</h2>
                <p class="text-muted">Bạn có thể tạo yêu cầu từ đơn hàng đủ điều kiện.</p>
                <a class="btn btn-primary" href="${ctx}/my-orders">Xem đơn hàng</a>
            </div>
        </c:when>
        <c:otherwise>
            <p class="text-muted small" role="status">${fn:length(returnRequests)} yêu cầu</p>
            <c:forEach var="r" items="${returnRequests}">
                <c:url var="detailUrl" value="/return-exchange">
                    <c:param name="view" value="detail"/>
                    <c:param name="id" value="${r.requestId}"/>
                </c:url>
                <article class="return-card">
                    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
                        <div>
                            <h2 class="h5 mb-1"><a href="<c:out value='${detailUrl}'/>">Yêu cầu #${r.requestId}</a></h2>
                            <div class="text-muted small">Đơn #${r.orderId} · <fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy HH:mm"/> · ${fn:length(r.items)} SKU</div>
                        </div>
                        <span class="return-status">Quyết định: <c:out value="${returnLabels[r.requestStatus]}" default="Đang xác minh"/></span>
                    </div>
                    <c:forEach var="line" items="${r.items}">
                        <div class="return-line d-flex flex-wrap justify-content-between align-items-center gap-2">
                            <div class="sku"><strong><c:out value="${line.productName}"/></strong><div class="small text-muted">SL: ${line.quantity}</div></div>
                            <span class="return-status"><c:choose><c:when test="${line.itemStatus eq 'REFUND_DONE' and line.refundStatus ne 'SUCCESS'}">Đang xác minh hoàn tiền</c:when><c:otherwise><c:out value="${returnLabels[line.itemStatus]}" default="Đang xác minh"/></c:otherwise></c:choose></span>
                        </div>
                    </c:forEach>
                    <div class="mt-3 text-end"><a class="btn btn-outline-primary" href="<c:out value='${detailUrl}'/>">Xem chi tiết</a></div>
                </article>
            </c:forEach>
        </c:otherwise>
    </c:choose>
</section>
<%@include file="/WEB-INF/include/order-footer.jspf" %>
