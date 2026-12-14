<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<style>
    .sku-actions { display: flex; gap: 8px; justify-content: flex-end; }
    .sku-action-button { display: inline-grid; place-items: center; width: 38px; height: 38px; border: 1px solid #c7d2fe; border-radius: 10px; background: #fff; color: #1759d3; font-size: 17px; text-decoration: none; flex-shrink: 0; }
    .sku-action-button:hover { background: #eef4ff; border-color: #1759d3; color: #1759d3; }
    .sku-action-danger { border-color: #fecaca; color: #e63946; }
    .sku-action-danger:hover { background: #fff3f3; border-color: #e63946; color: #e63946; }
    .sku-action-button:disabled { opacity: .35; cursor: not-allowed; }
    .sku-action-button:focus-visible { outline: 3px solid #649bff; outline-offset: 2px; }
</style>
<div class="container-fluid px-0">
    <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
            <h1 class="h3 fw-bold mb-1">Quản lý SKU</h1>
            <p class="text-muted mb-0">Danh sách mã vật lý của từng chiếc hàng, theo sản phẩm và biến thể.</p>
        </div>
        <c:choose>
            <c:when test="${canManageSku}"><a class="btn btn-primary" href="${pageContext.request.contextPath}/product-sku?view=create" title="Thêm SKU"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>Thêm SKU</a></c:when>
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

            <section class="card border-0 shadow-sm rounded-4">
                <form method="get" action="${pageContext.request.contextPath}/product-sku" class="row g-3 p-4 border-bottom align-items-end" id="sku-global-filter">
                    <label class="col-lg-4">Tìm mã SKU hoặc tên sản phẩm<input type="search" name="q" class="form-control" maxlength="100" placeholder="Ví dụ: GARMIN-165-001" value="<c:out value='${skuSearch}'/>"></label>
                    <label class="col-lg-3">Sản phẩm<select name="filterProductId" class="form-select"><option value="">Tất cả sản phẩm</option><c:forEach items="${skuProducts}" var="p"><option value="${p.productId}" ${selectedProductId eq p.productId ? 'selected' : ''}><c:out value="${p.productName}"/></option></c:forEach></select></label>
                    <label class="col-lg-3">Trạng thái<select name="scope" class="form-select"><option value="all" ${not availableOnly ? 'selected' : ''}>Tất cả mã</option><option value="available" ${availableOnly ? 'selected' : ''}>Chỉ mã có thể gán</option></select></label>
                    <div class="col-lg-2"><button type="submit" class="btn btn-primary w-100">Lọc danh sách</button></div>
                </form>

                <div class="table-responsive">
                    <table class="table align-middle mb-0" id="sku-global-table">
                        <thead class="table-light"><tr><th class="ps-4">Mã vật lý / SKU</th><th>Sản phẩm</th><th>Biến thể</th><th>Trạng thái</th><c:if test="${canManageSku}"><th class="text-end pe-4">Thao tác</th></c:if></tr></thead>
                        <tbody>
                            <c:forEach items="${skuList}" var="sku">
                                <c:set var="p" value="${skuProductMap[sku.productId]}"/>
                                <c:set var="state" value="${skuStates[sku.skuId]}"/>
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
                                    <c:if test="${canManageSku}">
                                        <td class="text-end pe-4"><div class="sku-actions">
                                            <c:choose>
                                                <c:when test="${state ne 'ALLOCATED' and state ne 'HISTORY'}">
                                                    <button type="button" class="sku-action-button sku-edit-button" title="Chỉnh sửa SKU" aria-label="Chỉnh sửa SKU <c:out value='${sku.skuCode}'/>" data-bs-toggle="modal" data-bs-target="#sku-edit-modal" data-sku-id="${sku.skuId}" data-product-id="${sku.productId}" data-variant-id="${sku.variantId}" data-code="<c:out value='${sku.skuCode}'/>" data-active="${sku.active}" data-product-name="<c:out value='${p.productName}'/>"><i class="bi bi-pencil-square" aria-hidden="true"></i></button>
                                                </c:when>
                                                <c:otherwise><button type="button" class="sku-action-button" disabled title="Mã đã gán hoặc có lịch sử, không thể sửa" aria-label="Không thể chỉnh sửa SKU"><i class="bi bi-pencil-square" aria-hidden="true"></i></button></c:otherwise>
                                            </c:choose>
                                            <c:choose>
                                                <c:when test="${not skuReferenced[sku.skuId]}">
                                                    <c:url var="skuDeleteUrl" value="/product-sku"><c:param name="confirm" value="hardDelete"/><c:param name="returnTo" value="index"/><c:param name="productId" value="${sku.productId}"/><c:param name="skuId" value="${sku.skuId}"/></c:url>
                                                    <a class="sku-action-button sku-action-danger sku-delete-link" href="${skuDeleteUrl}" title="Xóa SKU" aria-label="Xóa SKU <c:out value='${sku.skuCode}'/>"><i class="bi bi-trash" aria-hidden="true"></i></a>
                                                </c:when>
                                                <c:otherwise><button type="button" class="sku-action-button sku-action-danger" disabled title="Mã có dữ liệu tham chiếu, không thể xóa" aria-label="Không thể xóa SKU"><i class="bi bi-trash" aria-hidden="true"></i></button></c:otherwise>
                                            </c:choose>
                                        </div></td>
                                    </c:if>
                                </tr>
                            </c:forEach>
                            <c:if test="${empty skuList}"><tr><td colspan="${canManageSku ? 5 : 4}" class="text-center text-muted py-5">Không tìm thấy mã SKU phù hợp bộ lọc.</td></tr></c:if>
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

<c:if test="${canManageSku and not skuLoadError}">
    <div class="modal fade" id="sku-edit-modal" tabindex="-1" aria-labelledby="sku-edit-title" aria-hidden="true">
        <div class="modal-dialog modal-dialog-centered"><div class="modal-content">
            <form method="post" action="${pageContext.request.contextPath}/product-sku" id="sku-edit-form">
                <div class="modal-header"><h2 class="modal-title fs-5" id="sku-edit-title">Chỉnh sửa SKU</h2><button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Đóng"></button></div>
                <div class="modal-body">
                    <input type="hidden" name="action" value="update">
                    <input type="hidden" name="returnTo" value="index">
                    <input type="hidden" name="productId">
                    <input type="hidden" name="variantId">
                    <input type="hidden" name="skuId">
                    <input type="hidden" name="oldCode">
                    <input type="hidden" name="oldActive">
                    <p id="sku-edit-product" class="small text-muted mb-3"></p>
                    <div class="mb-3"><label for="sku-edit-code" class="form-label">Mã SKU</label><input id="sku-edit-code" class="form-control font-monospace" type="text" name="skuCode" maxlength="100" required autocomplete="off"></div>
                    <div><label for="sku-edit-active" class="form-label">Trạng thái</label><select id="sku-edit-active" name="isActive" class="form-select"><option value="true">Đang hoạt động</option><option value="false">Ngừng hoạt động</option></select></div>
                </div>
                <div class="modal-footer"><button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Hủy</button><button type="submit" class="btn btn-primary">Lưu thay đổi</button></div>
            </form>
        </div></div>
    </div>
    <script>
    (() => {
        const modal = document.getElementById('sku-edit-modal');
        const form = document.getElementById('sku-edit-form');
        modal.addEventListener('show.bs.modal', event => {
            const button = event.relatedTarget;
            if (!button) { event.preventDefault(); return; }
            const data = button.dataset;
            form.elements.productId.value = data.productId;
            form.elements.variantId.value = data.variantId;
            form.elements.skuId.value = data.skuId;
            form.elements.oldCode.value = form.elements.skuCode.value = data.code;
            form.elements.oldActive.value = form.elements.isActive.value = data.active;
            document.getElementById('sku-edit-product').textContent = data.productName;
        });
        modal.addEventListener('shown.bs.modal', () => form.elements.skuCode.focus());
    })();
    </script>
</c:if>
<%@include file="/WEB-INF/include/footer.jsp"%>
