<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/management-sku.css">

<c:choose><c:when test="${param.screen eq 'createVariant' and canManageSku and not skuLoadError}"><%@include file="/WEB-INF/sku/variant-form.jspf"%></c:when><c:when test="${param.screen eq 'images' and canManageSku and not skuLoadError}"><%@include file="/WEB-INF/sku/images.jspf"%></c:when><c:otherwise>
<div class="sku-management">

    <c:if test="${skuLoadError}">
        <div role="alert" class="alert alert-danger">
            Không thể tải danh sách SKU.
            <a class="alert-link" href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}&amp;scope=${skuStatusFilter}">Thử lại</a>
        </div>
    </c:if>
    <c:if test="${not skuLoadError}">
        <!-- THÔNG BÁO -->
        <c:if test="${not empty sessionScope.errorMsg}">
            <div class="alert alert-danger alert-dismissible fade show">
                <c:out value="${sessionScope.errorMsg}"/>
                <button type="button" class="btn-close"
                        data-bs-dismiss="alert"
                        aria-label="Đóng"></button>
            </div>
            <c:remove var="errorMsg" scope="session"/>
        </c:if>

        <c:if test="${not empty sessionScope.successMsg}">
            <div class="alert alert-success alert-dismissible fade show">
                <c:out value="${sessionScope.successMsg}"/>
                <button type="button" class="btn-close"
                        data-bs-dismiss="alert"
                        aria-label="Đóng"></button>
            </div>
            <c:remove var="successMsg" scope="session"/>
        </c:if>

        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4 management-page-heading">
            <div><h1 class="mb-1">Quản lý SKU</h1><p class="text-muted mb-0"><c:out value="${product.productName}"/> · Danh sách mã vật lý theo biến thể.</p></div>
            <c:if test="${canManageSku}"><a class="btn btn-primary management-create" href="${pageContext.request.contextPath}/product-sku?view=create&amp;productId=${product.productId}"><i class="bi bi-plus-lg me-1" aria-hidden="true"></i>Thêm SKU</a></c:if>
        </div>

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

        <c:if test="${canManageSku}">
            <a class="btn btn-outline-primary mb-4" href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}&amp;screen=createVariant"><i class="bi bi-plus-lg" aria-hidden="true"></i> Tạo biến thể mới</a>
        </c:if>

        <!-- =================================== -->
        <!-- 4. BẢNG DANH SÁCH SKU             -->
        <!-- =================================== -->

        <div id="sku-unit-list" class="card-custom">
            <div class="card-body p-0">

                <div class="p-4 border-bottom d-flex
                     justify-content-between align-items-center">
                    <h5 class="fw-bold mb-0">Danh sách từng chiếc hàng</h5>

                    <span class="badge bg-light text-dark border">
                        ${skuResultCount} mã vật lý
                    </span>
                </div>

                <form method="get" action="${pageContext.request.contextPath}/product-sku" class="management-filters" id="sku-filter-form">
<input type="hidden" name="productId" value="${product.productId}">
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" name="q" class="form-control" maxlength="100" placeholder="Ví dụ: GARMIN-165-001" value="<c:out value='${skuSearch}'/>"></span></label><label class="management-filter-field"><span>Biến thể</span><select name="variantId" class="form-select"><option value="">Tất cả biến thể</option>
                            <c:forEach items="${variants}" var="v"><option value="${v.variantId}" ${selectedVariantId eq v.variantId ? 'selected' : ''}>#${v.variantId}<c:forEach items="${v.attributeValues}" var="a"> · <c:out value="${a.displayValue}"/></c:forEach></option></c:forEach>
                        </select></label><label class="management-filter-field"><span>Trạng thái</span><select name="scope" class="form-select"><option value="all" ${skuStatusFilter eq 'all' ? 'selected' : ''}>Tất cả trạng thái</option><option value="active" ${skuStatusFilter eq 'active' ? 'selected' : ''}>Đang hoạt động</option><option value="inactive" ${skuStatusFilter eq 'inactive' ? 'selected' : ''}>Ngừng hoạt động</option></select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
                <div class="table-responsive">
                    <table class="table table-custom align-middle mb-0">

                        <thead class="table-light">
                            <tr>
                                <th class="ps-4">MÃ VẬT LÝ / SERIAL</th>
                                <th>BIẾN THỂ</th>
                                <th>TRẠNG THÁI</th>
                                    <c:if test="${canManageSku}">
                                    <th class="text-end pe-4">THAO TÁC</th>
                                    </c:if>
                            </tr>
                        </thead>

                        <tbody>
                            <c:choose>
                                <c:when test="${not empty skuList}">

                                    <c:forEach items="${skuList}" var="sku">

                                        <tr>
                                            <td class="ps-4">
                                                <div class="fw-bold font-monospace text-break">
                                                    <c:out value="${sku.skuCode}"/>
                                                </div>

                                            </td>

                                            <td>

                                                <div class="small text-muted">Biến thể #${sku.variantId}</div>
                                                <c:choose>
                                                    <c:when test="${not empty sku.attributeValues}">
                                                        <div class="d-flex flex-wrap gap-1">
                                                            <c:forEach items="${sku.attributeValues}"
                                                                       var="attr">
                                                                <span class="badge bg-light
                                                                      text-dark border">
                                                                    <c:out value="${attr.attributeName}"/>:
                                                                    <c:choose>
                                                                        <c:when test="${attr.textValue ne null}">
                                                                            <c:out value="${attr.textValue}"/>
                                                                        </c:when>
                                                                        <c:when test="${attr.numericValue ne null}">
                                                                            <c:out value="${attr.numericValue}"/>
                                                                        </c:when>
                                                                        <c:when test="${attr.booleanValue ne null}">
                                                                            ${attr.booleanValue ? 'Có' : 'Không'}
                                                                        </c:when>
                                                                    </c:choose>
                                                                </span>
                                                            </c:forEach>
                                                        </div>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="text-muted small">
                                                            Không có
                                                        </span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </td>

                                            <td><span class="badge ${sku.active ? 'bg-success-subtle text-success' : 'bg-secondary-subtle text-secondary'}">${sku.active ? 'Đang hoạt động' : 'Ngừng hoạt động'}</span></td>

                                            <c:if test="${canManageSku}">
                                                <td class="text-end pe-4">
                                                    <div class="d-flex flex-wrap
                                                         justify-content-end gap-1">

                                                        <c:if test="${skuStates[sku.skuId] ne 'ALLOCATED' and skuStates[sku.skuId] ne 'HISTORY'}">
                                                            <a class="sku-action-button management-action" href="${pageContext.request.contextPath}/product-sku?view=edit&amp;skuId=${sku.skuId}" title="Chỉnh sửa SKU" aria-label="Chỉnh sửa SKU <c:out value='${sku.skuCode}'/>"><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Chỉnh sửa SKU</span></a>
                                                        </c:if>

                                                        <c:url var="skuImagesUrl" value="/product-sku"><c:param name="productId" value="${product.productId}"/><c:param name="variantId" value="${selectedVariantId}"/><c:param name="scope" value="${skuStatusFilter}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage}"/><c:param name="screen" value="images"/><c:param name="itemId" value="${sku.skuId}"/></c:url><a class="management-action" href="${fn:escapeXml(skuImagesUrl)}" title="Ảnh SKU" aria-label="Ảnh SKU" ><i class="bi bi-images" aria-hidden="true"></i><span class="visually-hidden">Ảnh SKU</span></a>

                                                        <c:choose>
                                                            <c:when test="${skuStates[sku.skuId] eq 'ALLOCATED' or skuStates[sku.skuId] eq 'HISTORY'}">
                                                                <span class="small text-muted">Mã đã có lịch sử, được bảo vệ</span>
                                                            </c:when>
                                                            <c:otherwise>
                                                                <c:if test="${sku.active}">
                                                                    <a class="btn btn-sm btn-outline-danger management-action management-action-danger"
                                                                       href="${pageContext.request.contextPath}/product-sku?confirm=delete&amp;productId=${product.productId}&amp;skuId=${sku.skuId}" title="Ngừng sử dụng mã" aria-label="Ngừng sử dụng mã"><i class="bi bi-pause-circle" aria-hidden="true"></i><span class="visually-hidden">Ngừng sử dụng mã</span></a>
                                                                </c:if>
                                                                <c:choose>
                                                                    <c:when test="${not skuReferenced[sku.skuId]}">
                                                                        <a class="btn btn-sm btn-danger management-action management-action-danger" href="${pageContext.request.contextPath}/product-sku?confirm=hardDelete&amp;productId=${product.productId}&amp;skuId=${sku.skuId}" title="Xóa vĩnh viễn" aria-label="Xóa vĩnh viễn"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">Xóa vĩnh viễn</span></a>
                                                                    </c:when>
                                                                    <c:otherwise><span class="small text-muted">Mã đang có tham chiếu, không thể xóa.</span></c:otherwise>
                                                                </c:choose>
                                                            </c:otherwise>
                                                        </c:choose>
                                                    </div>
                                                </td>
                                            </c:if>
                                        </tr>

                                    </c:forEach>

                                </c:when>

                                <c:otherwise>
                                    <tr>
                                        <td colspan="${canManageSku ? 4 : 3}"
                                            class="text-center text-muted py-5">
                                            <i class="bi bi-box-seam fs-2"></i>
                                            <p class="mt-2 mb-0">
                                                Không có mã vật lý phù hợp bộ lọc. ${canManageSku ? 'Chọn Thêm SKU để bổ sung mã cho biến thể.' : 'Liên hệ Admin nếu biến thể chưa có mã khả dụng.'}
                                            </p>
                                        </td>
                                    </tr>
                                </c:otherwise>
                            </c:choose>
                        </tbody>
                    </table>
                </div>
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 p-4 border-top" id="sku-pagination">
                    <span class="small text-muted">Trang ${skuPage}/${skuPageCount} · ${skuResultCount} mã · 20 mã mỗi trang</span>
                    <div class="d-flex gap-2">
                        <c:if test="${skuPage gt 1}"><c:url var="skuPrev" value="/product-sku"><c:param name="productId" value="${product.productId}"/><c:param name="variantId" value="${selectedVariantId}"/><c:param name="scope" value="${skuStatusFilter}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage - 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${skuPrev}">Trang trước</a></c:if>
                        <c:if test="${skuPage lt skuPageCount}"><c:url var="skuNext" value="/product-sku"><c:param name="productId" value="${product.productId}"/><c:param name="variantId" value="${selectedVariantId}"/><c:param name="scope" value="${skuStatusFilter}"/><c:param name="q" value="${skuSearch}"/><c:param name="page" value="${skuPage + 1}"/></c:url><a class="btn btn-sm btn-outline-secondary" href="${skuNext}">Trang sau</a></c:if>
                    </div>
                </div>
            </div>
        </div>

        <!-- =================================== -->
        <!-- 5. CÁC MODAL NẰM NGOÀI TABLE     -->
        <!-- =================================== -->

        <c:if test="${canManageSku}">

        </c:if>

    </c:if>
</div>


</c:otherwise></c:choose>
<script src="${pageContext.request.contextPath}/assets/slidebar/js/management-forms.js?v=1" data-oecs-form="skuList" defer></script>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
