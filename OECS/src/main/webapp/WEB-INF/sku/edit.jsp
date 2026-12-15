<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management-sku.css">
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="sku-management sku-form-page">
    <a class="d-inline-flex align-items-center gap-2 text-decoration-none small mb-3" href="${ctx}/product-sku"><i class="bi bi-arrow-left" aria-hidden="true"></i>Quản lý SKU</a>
    <div class="mb-4"><h1 class="h3 fw-bold mb-2">Chỉnh sửa SKU</h1><p class="text-muted mb-0">Cập nhật mã vật lý và trạng thái của chiếc hàng.</p></div>
    <section class="card-custom">
        <div class="p-4 border-bottom"><div class="row g-3">
            <div class="col-md-6"><div class="small text-muted mb-2">Sản phẩm</div><div class="fw-semibold"><c:out value="${product.productName}"/></div></div>
            <div class="col-md-6"><div class="small text-muted mb-2">Biến thể</div><div><c:if test="${empty sku.attributeValues}">Biến thể #${sku.variantId}</c:if><c:forEach items="${sku.attributeValues}" var="attribute" varStatus="loop">${not loop.first ? ' · ' : ''}<c:out value="${attribute.attributeName}"/>: <c:out value="${attribute.displayValue}"/></c:forEach></div></div>
        </div></div>
        <form method="post" action="${ctx}/product-sku" id="sku-edit-form">
            <input type="hidden" name="action" value="update">
            <input type="hidden" name="returnTo" value="index">
            <input type="hidden" name="productId" value="${sku.productId}">
            <input type="hidden" name="variantId" value="${sku.variantId}">
            <input type="hidden" name="skuId" value="${sku.skuId}">
            <input type="hidden" name="oldCode" value="<c:out value='${sku.skuCode}'/>">
            <input type="hidden" name="oldActive" value="${sku.active}">
            <div class="p-4"><div class="row g-4">
                <div class="col-md-8"><label for="sku-edit-code" class="form-label fw-semibold">Mã SKU</label><input id="sku-edit-code" class="form-control font-monospace" type="text" name="skuCode" value="<c:out value='${sku.skuCode}'/>" maxlength="100" required autocomplete="off" autofocus></div>
                <div class="col-md-4"><label for="sku-edit-active" class="form-label fw-semibold">Trạng thái</label><select id="sku-edit-active" name="isActive" class="form-select"><option value="true" ${sku.active ? 'selected' : ''}>Đang hoạt động</option><option value="false" ${not sku.active ? 'selected' : ''}>Ngừng hoạt động</option></select></div>
            </div></div>
            <div class="d-flex justify-content-end gap-2 p-4 border-top"><a class="btn btn-outline-secondary" href="${ctx}/product-sku">Hủy</a><button type="submit" class="btn btn-primary">Lưu thay đổi</button></div>
        </form>
    </section>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
