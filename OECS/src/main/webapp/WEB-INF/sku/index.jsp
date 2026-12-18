<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management-sku.css">

<div class="sku-management">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4 management-page-heading">
        <div>
            <h1 class="h3 fw-bold mb-1">Quản lý SKU</h1>
            <p class="text-muted mb-0">Danh sách mã vật lý của từng chiếc hàng, theo sản phẩm và biến thể.</p>
        </div>
        <c:if test="${canManageSku}"><a class="btn btn-primary fw-semibold px-3 py-2 shadow-sm rounded-3 management-create" href="${pageContext.request.contextPath}/product-sku?view=create" title="Thêm SKU"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>Thêm SKU</a></c:if>
    </div>

    <c:if test="${not empty sessionScope.errorMsg}"><div class="alert alert-danger" role="alert"><c:out value="${sessionScope.errorMsg}"/></div><c:remove var="errorMsg" scope="session"/></c:if>
    <c:if test="${not empty sessionScope.successMsg}"><div class="alert alert-success" role="status"><c:out value="${sessionScope.successMsg}"/></div><c:remove var="successMsg" scope="session"/></c:if>

    <c:choose>
        <c:when test="${skuLoadError}">
            <div class="alert alert-danger" role="alert">Không thể tải danh sách mã SKU. <a class="alert-link" href="${pageContext.request.contextPath}/product-sku">Thử lại</a></div>
        </c:when>
        <c:otherwise>

    <div class="row g-3 mb-4 management-summary" aria-label="Tổng quan SKU">
        <div class="col-4">
            <div class="stat-card h-100">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Tổng mã SKU</span>
                    <span class="badge bg-primary-subtle text-primary rounded-pill"><i class="bi bi-upc-scan" aria-hidden="true"></i></span>
                </div>
                <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                    <span class="fs-3 fw-bold text-dark">${skuTotalCount}</span>
                    <span class="text-muted fs-7">Mã vật lý</span>
                </div>
            </div>
        </div>
        <div class="col-4">
            <div class="stat-card h-100">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Có thể gán</span>
                    <span class="badge bg-success-subtle text-success rounded-pill"><i class="bi bi-box-seam" aria-hidden="true"></i></span>
                </div>
                <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                    <span class="fs-3 fw-bold text-dark">${skuAvailableCount}</span>
                    <span class="text-success fs-7">Mã khả dụng</span>
                </div>
            </div>
        </div>

    </div>

            <section class="card-custom">
                <form method="get" action="${pageContext.request.contextPath}/product-sku" class="management-filters" id="sku-global-filter">

<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" name="q" class="form-control" maxlength="100" placeholder="Tìm mã SKU hoặc tên sản phẩm" value="<c:out value='${skuSearch}'/>"></span></label><label class="management-filter-field"><span>Trạng thái</span><select name="scope" class="form-select"><option value="all" ${skuStatusFilter eq 'all' ? 'selected' : ''}>Tất cả trạng thái</option><option value="active" ${skuStatusFilter eq 'active' ? 'selected' : ''}>Đang hoạt động</option><option value="inactive" ${skuStatusFilter eq 'inactive' ? 'selected' : ''}>Ngừng hoạt động</option></select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/product-sku"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>

                <div class="table-responsive">
                    <table class="table table-custom align-middle mb-0" id="sku-global-table">
                        <thead ><tr><th class="ps-4">Mã vật lý / SKU</th><th>Sản phẩm</th><th>Biến thể</th><th>Trạng thái</th><c:if test="${canManageSku}"><th class="text-end pe-4">Thao tác</th></c:if></tr></thead>
                        <tbody>
                            <c:forEach items="${skuList}" var="sku">
                                <c:set var="p" value="${skuProductMap[sku.productId]}"/>
                                <c:set var="state" value="${skuStates[sku.skuId]}"/>
                                <tr>
                                    <td class="ps-4"><strong class="font-monospace text-break"><c:out value="${sku.skuCode}"/></strong></td>
                                    <td><c:out value="${p.productName}" default="Sản phẩm không khả dụng"/></td>
                                    <td><c:if test="${empty sku.attributeValues}">Biến thể #${sku.variantId}</c:if><c:forEach items="${sku.attributeValues}" var="a"><div class="small"><c:out value="${a.attributeName}"/>: <c:out value="${a.displayValue}"/></div></c:forEach></td>
                                    <td><span class="badge ${sku.active ? 'bg-success-subtle text-success' : 'bg-secondary-subtle text-secondary'}">${sku.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}</span></td>
                                    <c:if test="${canManageSku}">
                                        <td class="text-end pe-4"><div class="sku-actions">
                                            <c:choose>
                                                <c:when test="${state ne 'ALLOCATED' and state ne 'HISTORY'}">
                                                    <c:url var="skuEditUrl" value="/product-sku"><c:param name="view" value="edit"/><c:param name="skuId" value="${sku.skuId}"/></c:url>
                                                    <a class="sku-action-button sku-edit-link management-action" href="${skuEditUrl}" title="Chỉnh sửa SKU" aria-label="Chỉnh sửa SKU <c:out value='${sku.skuCode}'/>"><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Chỉnh sửa SKU</span></a>
                                                </c:when>
                                                <c:otherwise><button type="button" class="sku-action-button management-action" disabled title="Mã đã gán hoặc có lịch sử, không thể sửa" aria-label="Không thể chỉnh sửa SKU"><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Mã đã gán hoặc có lịch sử, không thể sửa</span></button></c:otherwise>
                                            </c:choose>
                                            <c:choose>
                                                <c:when test="${not skuReferenced[sku.skuId]}">
                                                    <c:url var="skuDeleteUrl" value="/product-sku"><c:param name="confirm" value="hardDelete"/><c:param name="returnTo" value="index"/><c:param name="productId" value="${sku.productId}"/><c:param name="skuId" value="${sku.skuId}"/></c:url>
                                                    <a class="sku-action-button sku-action-danger sku-delete-link management-action management-action-danger" href="${skuDeleteUrl}" title="Xóa SKU" aria-label="Xóa SKU <c:out value='${sku.skuCode}'/>"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">Xóa SKU</span></a>
                                                </c:when>
                                                <c:otherwise><button type="button" class="sku-action-button sku-action-danger management-action management-action-danger" disabled title="Mã có dữ liệu tham chiếu, không thể xóa" aria-label="Không thể xóa SKU"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">Mã có dữ liệu tham chiếu, không thể xóa</span></button></c:otherwise>
                                            </c:choose>
                                        </div></td>
                                    </c:if>
                                </tr>
                            </c:forEach>
                            <c:if test="${empty skuList}"><tr><td colspan="${canManageSku ? 5 : 4}" class="text-center text-muted py-5">Không tìm thấy mã SKU phù hợp bộ lọc.</td></tr></c:if>
                        </tbody>
                    </table>
                </div>

                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 p-3 border-top" id="sku-global-pagination">
                    <span class="small text-muted">Trang ${skuPage}/${skuPageCount} · ${skuResultCount} mã · 20 mã mỗi trang</span>
                    <div class="d-flex gap-2">
                        <c:if test="${skuPage gt 1}"><c:url var="prev" value="/product-sku"><c:param name="scope" value="${skuStatusFilter}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage - 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${prev}">Trang trước</a></c:if>
                        <c:if test="${skuPage lt skuPageCount}"><c:url var="next" value="/product-sku"><c:param name="scope" value="${skuStatusFilter}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage + 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${next}">Trang sau</a></c:if>
                    </div>
                </div>
            </section>
        </c:otherwise>
    </c:choose>
</div>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
