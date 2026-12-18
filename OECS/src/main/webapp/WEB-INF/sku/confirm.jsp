<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management-sku.css">
<c:url var="skuPath" value="/product-sku"/>
<c:url var="cancelSkuUrl" value="/product-sku"><c:if test="${not returnToSkuIndex}"><c:param name="productId" value="${sku.productId}"/></c:if></c:url>
<div class="sku-management sku-confirm-page">
    <section class="card-custom p-4">
        <h1 class="h4 mb-3">${permanent ? 'Xóa SKU' : 'Ngừng sử dụng SKU'}</h1>
        <p class="fs-5 text-break"><strong><c:out value="${sku.skuCode}"/></strong></p>
        <p>Sản phẩm #${sku.productId} · Biến thể #${sku.variantId}<br>
            Trạng thái mã vật lý hiện tại — ${sku.active ? 'Đang hoạt động' : 'Đã ngừng bán'}</p>
            <c:choose>
                <c:when test="${permanent}">
                <p class="alert alert-danger">Thao tác này không thể hoàn tác. Hệ thống sẽ kiểm tra lại điều kiện xóa và lịch sử liên quan.</p>
            </c:when>
            <c:otherwise>
                <p class="alert alert-warning">Mã vật lý sẽ ngừng hoạt động. Mã và lịch sử của chiếc hàng vẫn được lưu.</p>
            </c:otherwise>
        </c:choose>
        <p>Thao tác chỉ áp dụng cho mã vật lý đã chọn.</p>
        <form method="post" action="${skuPath}" class="d-flex gap-2 justify-content-end">
            <input type="hidden" name="productId" value="${sku.productId}">
            <c:if test="${returnToSkuIndex}"><input type="hidden" name="returnTo" value="index"></c:if>
            <input type="hidden" name="skuId" value="${sku.skuId}">
            <input type="hidden" name="action" value="${permanent ? 'hardDelete' : 'delete'}">
            <input type="hidden" name="deleteToken" value="<c:out value='${deleteToken}'/>">
            <a class="btn btn-outline-secondary" href="${cancelSkuUrl}">Hủy</a>
            <button class="btn btn-danger" type="submit" name="confirmed" value="yes">
                ${permanent ? 'Xác nhận xóa' : 'Xác nhận ngừng sử dụng'}
            </button>
        </form>
    </section>
</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
