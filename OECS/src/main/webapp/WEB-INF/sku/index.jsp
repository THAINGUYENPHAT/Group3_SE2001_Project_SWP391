<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<div class="container-fluid px-0">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
            <h1 class="h3 fw-bold mb-1">Quản lý SKU</h1>
            <p class="text-muted mb-0">Danh sách mã vật lý của từng chiếc hàng, theo sản phẩm và biến thể.</p>
        </div>
        <c:choose>
            <c:when test="${canManageSku}"><button type="button" class="btn btn-primary" data-bs-toggle="collapse" data-bs-target="#sku-create-product" aria-expanded="false" aria-controls="sku-create-product"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>Thêm mã SKU</button></c:when>
            <c:otherwise><span class="badge bg-secondary-subtle text-secondary border px-3 py-2">Staff · Chỉ tra cứu</span></c:otherwise>
        </c:choose>
    </div>

    <c:if test="${not empty sessionScope.errorMsg}"><div class="alert alert-danger" role="alert"><c:out value="${sessionScope.errorMsg}"/></div><c:remove var="errorMsg" scope="session"/></c:if>
    <c:if test="${not empty sessionScope.successMsg}"><div class="alert alert-success" role="status"><c:out value="${sessionScope.successMsg}"/></div><c:remove var="successMsg" scope="session"/></c:if>

    <c:choose>
        <c:when test="${skuLoadError}">
            <div class="alert alert-danger" role="alert">Không thể tải danh sách mã SKU. <a class="alert-link" href="${pageContext.request.contextPath}/product-sku">Thử lại</a></div>
        </c:when>
        <c:otherwise>
            <c:if test="${canManageSku}">
                <section class="collapse mb-4" id="sku-create-product">
                    <form method="get" action="${pageContext.request.contextPath}/product-sku" class="card border-0 shadow-sm rounded-4 p-4">
                        <h2 class="h5">Thêm mã cho biến thể có sẵn</h2>
                        <p class="text-muted small">Chọn sản phẩm, sau đó chọn biến thể và nhập mã vật lý cho từng chiếc.</p>
                        <div class="row g-3 align-items-end">
                            <label class="col-md-8">Sản phẩm<select name="productId" class="form-select" required><option value="">Chọn sản phẩm</option><c:forEach items="${skuProducts}" var="p"><c:if test="${p.active}"><option value="${p.productId}"><c:out value="${p.productName}"/></option></c:if></c:forEach></select></label>
                            <div class="col-md-4"><button type="submit" class="btn btn-primary">Chọn biến thể và thêm mã</button></div>
                        </div>
                    </form>
                </section>
            </c:if>

            <section class="card border-0 shadow-sm rounded-4">
                <form method="get" action="${pageContext.request.contextPath}/product-sku" class="row g-3 p-4 border-bottom align-items-end" id="sku-global-filter">
                    <label class="col-lg-4">Tìm mã SKU hoặc tên sản phẩm<input type="search" name="q" class="form-control" maxlength="100" placeholder="Ví dụ: GARMIN-165-001" value="<c:out value='${skuSearch}'/>"></label>
                    <label class="col-lg-3">Sản phẩm<select name="filterProductId" class="form-select"><option value="">Tất cả sản phẩm</option><c:forEach items="${skuProducts}" var="p"><option value="${p.productId}" ${selectedProductId eq p.productId ? 'selected' : ''}><c:out value="${p.productName}"/></option></c:forEach></select></label>
                    <label class="col-lg-3">Trạng thái<select name="scope" class="form-select"><option value="all" ${not availableOnly ? 'selected' : ''}>Tất cả mã</option><option value="available" ${availableOnly ? 'selected' : ''}>Chỉ mã có thể gán</option></select></label>
                    <div class="col-lg-2"><button type="submit" class="btn btn-primary w-100">Lọc danh sách</button></div>
                </form>

                <div class="table-responsive">
                    <table class="table align-middle mb-0" id="sku-global-table">
                        <thead class="table-light"><tr><th class="ps-4">Mã vật lý / SKU</th><th>Sản phẩm</th><th>Biến thể</th><th>Trạng thái</th><th class="text-end pe-4">Thao tác</th></tr></thead>
                        <tbody>
                            <c:forEach items="${skuList}" var="sku">
                                <c:set var="p" value="${skuProductMap[sku.productId]}"/>
                                <c:set var="state" value="${skuStates[sku.skuId]}"/>
                                <c:url var="skuDetailUrl" value="/product-sku"><c:param name="productId" value="${sku.productId}"/><c:param name="variantId" value="${sku.variantId}"/><c:param name="scope" value="all"/><c:param name="q" value="${sku.skuCode}"/></c:url>
                                <tr>
                                    <td class="ps-4"><strong class="font-monospace text-break"><c:out value="${sku.skuCode}"/></strong></td>
                                    <td><c:out value="${p.productName}" default="Sản phẩm không khả dụng"/></td>
                                    <td><c:if test="${empty sku.attributeValues}">Biến thể #${sku.variantId}</c:if><c:forEach items="${sku.attributeValues}" var="a"><div class="small"><c:out value="${a.attributeName}"/>: <c:out value="${a.displayValue}"/></div></c:forEach></td>
                                    <td><c:choose>
                                        <c:when test="${state eq 'AVAILABLE'}"><span class="badge bg-success-subtle text-success">Có thể gán</span></c:when>
                                        <c:when test="${state eq 'ALLOCATED'}"><span class="badge bg-primary-subtle text-primary">Đã gán cho đơn</span></c:when>
                                        <c:when test="${state eq 'HISTORY'}"><span class="badge bg-secondary-subtle text-secondary">Có lịch sử bán / trả hàng</span></c:when>
                                        <c:when test="${state eq 'INACTIVE'}"><span class="badge bg-secondary-subtle text-secondary">Ngừng hoạt động</span></c:when>
                                        <c:otherwise><span class="badge bg-warning-subtle text-warning">Chưa thể cấp hàng</span></c:otherwise>
                                    </c:choose></td>
                                    <td class="text-end pe-4"><div class="d-flex flex-wrap gap-2 justify-content-end">
                                        <a class="btn btn-sm btn-outline-primary" href="${skuDetailUrl}#sku-unit-list">${canManageSku and state ne 'ALLOCATED' and state ne 'HISTORY' ? 'Xem / sửa' : 'Chi tiết'}</a>
                                        <c:if test="${canManageSku}">
                                            <c:choose>
                                                <c:when test="${not skuReferenced[sku.skuId]}">
                                                    <c:url var="skuDeleteUrl" value="/product-sku"><c:param name="confirm" value="hardDelete"/><c:param name="returnTo" value="index"/><c:param name="productId" value="${sku.productId}"/><c:param name="skuId" value="${sku.skuId}"/></c:url>
                                                    <a class="btn btn-sm btn-outline-danger sku-delete-link" href="${skuDeleteUrl}">Xóa</a>
                                                </c:when>
                                                <c:otherwise><span class="small text-muted align-self-center">Mã có tham chiếu, không thể xóa</span></c:otherwise>
                                            </c:choose>
                                        </c:if>
                                    </div></td>
                                </tr>
                            </c:forEach>
                            <c:if test="${empty skuList}"><tr><td colspan="5" class="text-center text-muted py-5">Không tìm thấy mã SKU phù hợp bộ lọc.</td></tr></c:if>
                        </tbody>
                    </table>
                </div>

                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 p-4 border-top" id="sku-global-pagination">
                    <span class="small text-muted">Trang ${skuPage}/${skuPageCount} · ${skuResultCount} mã · 20 mã mỗi trang</span>
                    <div class="d-flex gap-2">
                        <c:if test="${skuPage gt 1}"><c:url var="prev" value="/product-sku"><c:param name="filterProductId" value="${selectedProductId}"/><c:param name="scope" value="${availableOnly ? 'available' : 'all'}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage - 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${prev}">Trang trước</a></c:if>
                        <c:if test="${skuPage lt skuPageCount}"><c:url var="next" value="/product-sku"><c:param name="filterProductId" value="${selectedProductId}"/><c:param name="scope" value="${availableOnly ? 'available' : 'all'}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage + 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${next}">Trang sau</a></c:if>
                    </div>
                </div>
            </section>
        </c:otherwise>
    </c:choose>
</div>

<%@include file="/WEB-INF/include/footer.jsp"%>
