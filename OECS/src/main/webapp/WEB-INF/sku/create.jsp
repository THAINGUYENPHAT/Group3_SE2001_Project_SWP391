<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management-sku.css">
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<div class="sku-management sku-form-page">
    <a class="d-inline-flex align-items-center gap-2 text-decoration-none small mb-3" href="${ctx}/product-sku"><i class="bi bi-arrow-left" aria-hidden="true"></i>Quản lý SKU</a>
    <div class="mb-4"><h1 class="h3 fw-bold mb-2">Thêm SKU</h1><p class="text-muted mb-0">Thêm mã vật lý cho từng chiếc hàng thuộc biến thể có sẵn.</p></div>
    <c:choose>
        <c:when test="${skuLoadError}"><div class="alert alert-danger" role="alert">Không thể tải dữ liệu để thêm SKU. <a class="alert-link" href="${ctx}/product-sku?view=create">Thử lại</a></div></c:when>
        <c:otherwise>
            <section class="card-custom">
                <div class="p-4 border-bottom">
                    <form method="get" action="${ctx}/product-sku" id="sku-create-product-form">
                        <input type="hidden" name="view" value="create">
                        <label class="form-label fw-semibold" for="sku-create-product">Sản phẩm</label>
                        <select id="sku-create-product" name="productId" class="form-select" onchange="this.form.requestSubmit()">
                            <option value="">Chọn sản phẩm</option>
                            <c:forEach items="${skuProducts}" var="p"><c:if test="${p.active}"><option value="${p.productId}" ${selectedProduct.productId eq p.productId ? 'selected' : ''}><c:out value="${p.productName}"/></option></c:if></c:forEach>
                        </select>
                        <noscript><button type="submit" class="btn btn-outline-primary mt-3">Chọn sản phẩm</button></noscript>
                    </form>
                </div>
                <form method="post" action="${ctx}/product-sku" id="sku-create-form">
                    <input type="hidden" name="action" value="create">
                    <input type="hidden" name="returnTo" value="index">
                    <input type="hidden" name="productId" value="${selectedProduct.productId}">
                    <div class="p-4">
                        <c:if test="${not empty selectedProduct and empty variants}"><div class="alert alert-warning" role="alert">Sản phẩm chưa có biến thể đang hoạt động để thêm SKU.</div></c:if>
                        <div class="row g-4">
                            <div class="col-md-8"><label for="sku-create-variant" class="form-label fw-semibold">Biến thể</label><select id="sku-create-variant" name="variantId" class="form-select" required ${empty variants ? 'disabled' : ''}>
                                <option value="">Chọn biến thể</option>
                                <c:forEach items="${variants}" var="variant"><option value="${variant.variantId}"><c:if test="${empty variant.attributeValues}">Biến thể #${variant.variantId}</c:if><c:forEach items="${variant.attributeValues}" var="attribute" varStatus="loop">${not loop.first ? ' · ' : ''}<c:out value="${attribute.attributeName}"/>: <c:out value="${attribute.displayValue}"/></c:forEach></option></c:forEach>
                            </select></div>
                            <div class="col-md-4"><label for="sku-create-active" class="form-label fw-semibold">Trạng thái</label><select id="sku-create-active" name="isActive" class="form-select" ${empty variants ? 'disabled' : ''}><option value="true">Đang hoạt động</option><option value="false">Ngừng hoạt động</option></select></div>
                            <div class="col-12"><label for="sku-create-codes" class="form-label fw-semibold">Mã SKU</label><textarea id="sku-create-codes" name="skuCodes" class="form-control font-monospace" rows="5" maxlength="20200" placeholder="GARMIN-165-001&#10;GARMIN-165-002" required aria-describedby="sku-create-help" ${empty variants ? 'disabled' : ''}></textarea><p class="form-text mb-0" id="sku-create-help">Mỗi dòng một mã cho một chiếc hàng. Tối đa 200 mã/lần, 100 ký tự/mã; mã không được trùng trong hệ thống.</p></div>
                        </div>
                    </div>
                    <div class="d-flex justify-content-end gap-2 p-4 border-top"><a class="btn btn-outline-secondary" href="${ctx}/product-sku">Hủy</a><button class="btn btn-primary" type="submit" ${empty variants ? 'disabled' : ''}><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>Thêm SKU</button></div>
                </form>
            </section>
        </c:otherwise>
    </c:choose>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
