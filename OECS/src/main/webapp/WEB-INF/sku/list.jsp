<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<div class="container-fluid px-0">

    <!-- QUAY LẠI -->
    <div class="mb-3">
        <a href="${pageContext.request.contextPath}/product?view=list"
           class="text-decoration-none text-muted">
            <i class="bi bi-arrow-left me-1"></i>
            Quay lại danh sách sản phẩm
        </a>
    </div>

    <c:if test="${skuLoadError}">
        <div role="alert" class="alert alert-danger">
            Không thể tải danh sách SKU.
            <a class="alert-link" href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}&amp;scope=${availableOnly ? 'available' : 'all'}">Thử lại</a>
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

        <!-- =================================== -->
        <!-- 1. HEADER VÀ ĐIỀU HƯỚNG           -->
        <!-- =================================== -->

        <div class="card shadow-sm border-0 rounded-4 mb-4">
            <div class="card-body p-4">

                <div class="d-flex flex-wrap justify-content-between
                     align-items-center gap-3">

                    <div class="d-flex align-items-center">
                        <div class="bg-primary bg-opacity-10 text-primary
                             rounded d-flex align-items-center
                             justify-content-center me-3"
                             style="width:48px;height:48px;">
                            <i class="bi bi-tags fs-4"></i>
                        </div>

                        <div>
                            <h4 class="fw-bold mb-1">
                                Quản lý mã hàng vật lý (SKU)
                            </h4>
                            <div class="text-muted">
                                <c:out value="${product.productName}"/>
                            </div>
                            <small class="text-muted">
                                Product ID: #${product.productId}
                            </small>
                        </div>
                    </div>

                    <c:if test="${canManageSku}">
                        <div class="d-flex flex-wrap gap-2">

                            <a href="${pageContext.request.contextPath}/product?view=edit&amp;id=${product.productId}"
                               class="btn btn-outline-secondary">
                                <i class="bi bi-pencil-square me-1"></i>
                                Sửa sản phẩm
                            </a>

                            <!-- TÍNH NĂNG MỚI -->
                            <c:if test="${not empty variantAttributes}">
                                <a href="${pageContext.request.contextPath}/sku-bulk?productId=${product.productId}"
                                   class="btn btn-success">
                                    <i class="bi bi-grid-3x3-gap me-1"></i>
                                    Tạo biến thể hàng loạt
                                </a>
                            </c:if>

                        </div>

                    </c:if>
                </div>
            </div>
        </div>

        <!-- =================================== -->
        <!-- 2. THUỘC TÍNH BIẾN THỂ           -->
        <!-- =================================== -->

        <div class="card shadow-sm border-0 rounded-4 mb-4">
            <div class="card-body p-4">

                <h6 class="fw-bold mb-3">
                    <i class="bi bi-sliders me-2 text-primary"></i>
                    Thuộc Tính Biến Thể
                </h6>

                <c:choose>
                    <c:when test="${not empty variantAttributes}">

                        <div class="d-flex flex-wrap gap-2">
                            <c:forEach items="${variantAttributes}"
                                       var="config">
                                <span class="badge bg-primary-subtle
                                      text-primary border p-2">
                                    <c:out value="${config.attributeName}"/>
                                    <c:if test="${config.required}">
                                        <span class="text-danger">*</span>
                                    </c:if>
                                </span>
                            </c:forEach>
                        </div>

                        <div class="form-text mt-2">
                            Các thuộc tính xác định cấu hình dùng chung của biến thể.
                            Mỗi chiếc hàng thuộc biến thể có một mã vật lý riêng.
                        </div>
                    </c:when>

                    <c:otherwise>
                        <div class="alert alert-warning mb-0">
                            Danh mục chưa cấu hình thuộc tính biến thể.
                            Có thể thêm mã vật lý vào biến thể hiện có.
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>

        <c:if test="${canManageSku}">

            <section class="card shadow-sm border-0 rounded-4 mb-4 p-4">
                <h5>Thêm mã hàng vật lý / Serial</h5>
                <p class="text-muted">Mỗi mã định danh một chiếc hàng cụ thể, khác với tên sản phẩm và tổ hợp cấu hình. Nhập serial trên thiết bị hoặc mã quản lý nội bộ riêng của chiếc đó.</p>
                <p class="small text-muted">Ví dụ: cùng một biến thể có 3 chiếc thì cần 3 mã khác nhau. Thêm mã tại đây không tăng tồn kho; số lượng nhập kho được cập nhật tại Quản lý tồn kho.</p>
                <form method="post" action="${pageContext.request.contextPath}/product-sku" class="sku-form row g-3">
                    <input type="hidden" name="action" value="create">
                    <input type="hidden" name="productId" value="${product.productId}">
                    <label class="col-lg-6">Biến thể
                        <select name="variantId" class="form-select" required>
                            <option value="">Chọn biến thể đang kinh doanh</option>
                            <c:forEach items="${variants}" var="v">
                                <c:if test="${v.active}">
                                    <option value="${v.variantId}">#${v.variantId}
                                        <c:forEach items="${v.attributeValues}" var="a">
                                            · <c:out value="${a.attributeName}"/>: <c:out value="${a.displayValue}"/>
                                        </c:forEach>
                                        · <fmt:formatNumber value="${v.price}" pattern="#,##0"/> đ
                                    </option>
                                </c:if>
                            </c:forEach>
                        </select>
                    </label>
                    <label class="col-lg-6">Danh sách mã vật lý / Serial
                        <textarea name="skuCodes" class="form-control font-monospace" rows="4" required maxlength="20200" aria-describedby="physicalSkuHelp" placeholder="SN-000001&#10;SN-000002&#10;SN-000003"></textarea>
                        <span id="physicalSkuHelp" class="form-text">Mỗi dòng một mã riêng, tối đa 200 mã/lần và 100 ký tự/mã. Mã không được trùng trong toàn hệ thống.</span>
                    </label>
                    <label class="col-lg-6">Trạng thái mã vật lý
                        <select name="isActive" class="form-select">
                            <option value="true">Hoạt động</option>
                            <option value="false">Tạm ngừng</option>
                        </select>
                    </label>
                    <div class="text-end">
                        <button type="reset" class="btn btn-light">Hủy</button>
                        <button type="submit" class="btn btn-primary">Thêm mã vật lý</button>
                    </div>
                </form>
            </section>
            <details class="mb-4">
                <summary class="mb-2">Tạo biến thể mới kèm mã vật lý đầu tiên</summary>
                <div class="card shadow-sm border-0 rounded-4 mb-4">
                    <div class="card-body p-4">

                        <h5 class="fw-bold mb-4">
                            <i class="bi bi-plus-circle me-2 text-primary"></i>
                            Tạo biến thể mới
                        </h5>

                        <form action="${pageContext.request.contextPath}/product-sku"
                              method="POST"
                              class="sku-form">

                            <input type="hidden" name="action" value="createVariant">
                            <input type="hidden" name="productId"
                                   value="${product.productId}">

                            <div class="row g-3 mb-4">

                                <div class="col-md-6">
                                    <label class="form-label fw-semibold">
                                        Mã vật lý đầu tiên <span class="text-danger">*</span>
                                    </label>
                                    <input type="text" name="skuCode"
                                           class="form-control" maxlength="100"
                                           placeholder="VD: SN-IP15P-000001"
                                           required>
                                </div>

                                <div class="col-md-6">
                                    <label class="form-label fw-semibold">
                                        Trạng thái
                                    </label>
                                    <select name="isActive" class="form-select">
                                        <option value="true">Đang kinh doanh</option>
                                        <option value="false">Ngừng kinh doanh</option>
                                    </select>
                                </div>

                                <div class="col-md-4">
                                    <label class="form-label fw-semibold">
                                        Giá bán (VNĐ)
                                        <span class="text-danger">*</span>
                                    </label>
                                    <input type="text" name="priceStr"
                                           class="form-control money-input"
                                           inputmode="numeric"
                                           placeholder="27.990.000" required>
                                </div>

                                <div class="col-md-4">
                                    <label class="form-label fw-semibold">
                                        Giá niêm yết (VNĐ)
                                    </label>
                                    <input type="text" name="originalPriceStr"
                                           class="form-control money-input"
                                           inputmode="numeric"
                                           placeholder="29.990.000">
                                </div>


                                <div class="col-md-4">Tồn kho ban đầu bằng 0. Nhập hàng tại Quản lý tồn kho.</div>
                            </div>

                            <!-- FORM THUỘC TÍNH ĐỘNG -->
                            <c:if test="${not empty variantAttributes}">

                                <div class="border rounded-3 p-3 mb-4">
                                    <h6 class="fw-bold mb-3">
                                        Giá Trị Biến Thể
                                    </h6>

                                    <div class="row g-3">
                                        <c:forEach items="${variantAttributes}"
                                                   var="config">

                                            <div class="col-md-6">
                                                <label class="form-label fw-semibold">
                                                    <c:out value="${config.attributeName}"/>
                                                    <c:if test="${config.required}">
                                                        <span class="text-danger">*</span>
                                                    </c:if>
                                                </label>

                                                <input type="hidden" name="attributeIds"
                                                       value="${config.attributeId}">

                                                <c:choose>
                                                    <c:when test="${config.dataType eq 'BOOLEAN'}">
                                                        <select name="attributeValues"
                                                                class="form-select"
                                                                ${config.required ? 'required' : ''}>
                                                            <option value="">-- Chọn --</option>
                                                            <option value="true">Có</option>
                                                            <option value="false">Không</option>
                                                        </select>
                                                    </c:when>

                                                    <c:when test="${config.dataType eq 'NUMBER'}">
                                                        <input type="number"
                                                               name="attributeValues"
                                                               class="form-control"
                                                               step="0.0001"
                                                               ${config.required ? 'required' : ''}>
                                                    </c:when>

                                                    <c:otherwise>
                                                        <input type="text"
                                                               name="attributeValues"
                                                               class="form-control"
                                                               maxlength="255"
                                                               ${config.required ? 'required' : ''}>
                                                    </c:otherwise>
                                                </c:choose>

                                                <c:if test="${not empty config.unit}">
                                                    <div class="form-text">
                                                        Đơn vị:
                                                        <c:out value="${config.unit}"/>
                                                    </div>
                                                </c:if>
                                            </div>

                                        </c:forEach>
                                    </div>
                                </div>
                            </c:if>

                            <div class="text-end">
                                <button type="submit" class="btn btn-primary px-4">
                                    <i class="bi bi-plus-lg me-1"></i>
                                    Tạo biến thể và mã vật lý đầu tiên
                                </button>
                            </div>
                        </form>
                    </div>
                </div>
            </details>
        </c:if>

        <!-- =================================== -->
        <!-- 4. BẢNG DANH SÁCH SKU             -->
        <!-- =================================== -->

        <div class="card shadow-sm border-0 rounded-4">
            <div class="card-body p-0">

                <div class="p-4 border-bottom d-flex
                     justify-content-between align-items-center">
                    <h5 class="fw-bold mb-0">Danh sách từng chiếc hàng</h5>

                    <a class="btn btn-outline-primary btn-sm"
                       href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}&amp;scope=${availableOnly ? 'all' : 'available'}">
                        ${availableOnly ? 'Xem tất cả mã' : 'Chỉ xem mã có thể gán'}
                    </a>
                    <span class="badge bg-light text-dark border">
                        ${fn:length(skuList)} mã vật lý
                    </span>
                </div>

                <div class="table-responsive">
                    <table class="table align-middle mb-0">

                        <thead class="table-light">
                            <tr>
                                <th class="ps-4">MÃ VẬT LÝ / SERIAL</th>
                                <th>BIẾN THỂ</th>
                                <th>GIÁ BÁN</th>
                                <th>TỒN KHO BIẾN THỂ</th>
                                <th>TRẠNG THÁI</th>
                                <th>ẢNH SKU</th>
                                    <c:if test="${canManageSku}">
                                    <th class="text-end pe-4">THAO TÁC</th>
                                    </c:if>
                            </tr>
                        </thead>

                        <tbody>
                            <c:choose>
                                <c:when test="${not empty skuList}">

                                    <c:forEach items="${skuList}" var="sku">

                                        <c:set var="skuImages"
                                               value="${skuImagesBySkuId[sku.skuId]}"/>

                                        <tr>
                                            <td class="ps-4">
                                                <div class="fw-bold font-monospace text-break">
                                                    <c:out value="${sku.skuCode}"/>
                                                </div>
                                                <small class="text-muted">
                                                    1 chiếc · ID nội bộ #${sku.skuId}
                                                </small>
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

                                            <td>
                                                <div class="fw-semibold text-danger">
                                                    <fmt:formatNumber
                                                        value="${sku.price}"
                                                        pattern="#,##0"/> VNĐ
                                                </div>

                                                <c:if test="${sku.originalPrice ne null
                                                              and sku.originalPrice > 0}">
                                                      <div class="small text-muted
                                                           text-decoration-line-through">
                                                          <fmt:formatNumber
                                                              value="${sku.originalPrice}"
                                                              pattern="#,##0"/> VNĐ
                                                      </div>
                                                </c:if>
                                            </td>

                                            <td>
                                                <c:choose>
                                                    <c:when test="${sku.stockQuantity > 10}">
                                                        <span class="badge bg-success-subtle text-success border">
                                                            ${sku.stockQuantity} sản phẩm
                                                        </span>
                                                    </c:when>
                                                    <c:when test="${sku.stockQuantity > 0}">
                                                        <span class="badge bg-warning-subtle text-warning border">
                                                            ${sku.stockQuantity} sản phẩm
                                                        </span>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="badge bg-danger-subtle text-danger border">
                                                            Hết hàng
                                                        </span>
                                                    </c:otherwise>
                                                </c:choose>

                                                <div class="small">Giữ chỗ chung: ${sku.reservedQuantity}</div>
                                                <div class="small text-muted">Số lượng của cả biến thể</div>
                                            </td>

                                            <td>

                                                <c:out value="${sku.active ? 'Hoạt động' : 'Tạm ngừng'}"/>
                                                <div class="small">
                                                    <c:choose>
                                                        <c:when test="${skuStates[sku.skuId] eq 'ALLOCATED'}">Đã gán cho đơn</c:when>
                                                        <c:when test="${skuStates[sku.skuId] eq 'HISTORY'}">Có lịch sử bán hoặc trả hàng</c:when>
                                                        <c:when test="${skuStates[sku.skuId] eq 'AVAILABLE'}"><span class="text-success">Có thể gán</span></c:when>
                                                        <c:when test="${skuStates[sku.skuId] eq 'NO_STOCK'}">Hết hàng</c:when>
                                                        <c:otherwise>Không thể gán</c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </td>

                                            <td>
                                                <c:choose>
                                                    <c:when test="${not empty skuImages}">
                                                        <c:forEach items="${skuImages}"
                                                                   var="img"
                                                                   varStatus="st">
                                                            <c:if test="${st.first}">
                                                                <img src="${pageContext.request.contextPath}/${img.imageUrl}"
                                                                     alt="Ảnh SKU"
                                                                     class="img-thumbnail"
                                                                     style="width:55px;height:55px;object-fit:cover;">
                                                            </c:if>
                                                        </c:forEach>
                                                        <div class="small text-muted">
                                                            ${fn:length(skuImages)} ảnh
                                                        </div>
                                                    </c:when>
                                                    <c:otherwise>
                                                        <span class="text-muted small">
                                                            Chưa có
                                                        </span>
                                                    </c:otherwise>
                                                </c:choose>
                                            </td>

                                            <c:if test="${canManageSku}">
                                                <td class="text-end pe-4">
                                                    <div class="d-flex flex-wrap
                                                         justify-content-end gap-1">

                                                        <c:if test="${skuStates[sku.skuId] ne 'ALLOCATED' and skuStates[sku.skuId] ne 'HISTORY'}">
                                                            <button type="button"
                                                                    class="btn btn-sm btn-outline-primary"
                                                                    data-bs-toggle="modal"
                                                                    data-bs-target="#editModal${sku.skuId}">
                                                                <i class="bi bi-pencil"></i> Sửa
                                                            </button>
                                                        </c:if>

                                                        <button type="button"
                                                                class="btn btn-sm btn-outline-secondary"
                                                                data-bs-toggle="modal"
                                                                data-bs-target="#imagesModal${sku.skuId}">
                                                            <i class="bi bi-images"></i> Ảnh
                                                        </button>

                                                        <c:choose>
                                                            <c:when test="${skuStates[sku.skuId] eq 'ALLOCATED' or skuStates[sku.skuId] eq 'HISTORY'}">
                                                                <span class="small text-muted">Mã đã có lịch sử, được bảo vệ</span>
                                                            </c:when>
                                                            <c:otherwise>
                                                                <c:if test="${sku.active}">
                                                                    <a class="btn btn-sm btn-outline-danger"
                                                                       href="${pageContext.request.contextPath}/product-sku?confirm=delete&amp;productId=${product.productId}&amp;skuId=${sku.skuId}">Ngừng sử dụng mã</a>
                                                                </c:if>
                                                                <a class="btn btn-sm btn-danger"
                                                                   href="${pageContext.request.contextPath}/product-sku?confirm=hardDelete&amp;productId=${product.productId}&amp;skuId=${sku.skuId}">Xóa vĩnh viễn</a>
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
                                        <td colspan="${canManageSku ? 7 : 6}"
                                            class="text-center text-muted py-5">
                                            <i class="bi bi-box-seam fs-2"></i>
                                            <p class="mt-2 mb-0">
                                                ${availableOnly ? 'Không có mã vật lý có thể gán.' : 'Sản phẩm chưa có mã vật lý.'}
                                            </p>
                                        </td>
                                    </tr>
                                </c:otherwise>
                            </c:choose>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>

        <!-- =================================== -->
        <!-- 5. CÁC MODAL NẰM NGOÀI TABLE     -->
        <!-- =================================== -->

        <c:if test="${canManageSku}">
            <c:forEach items="${skuList}" var="sku">
                <c:if test="${skuStates[sku.skuId] ne 'ALLOCATED' and skuStates[sku.skuId] ne 'HISTORY'}">

                    <!-- MODAL SỬA SKU -->
                    <div class="modal fade"
                         id="editModal${sku.skuId}"
                         tabindex="-1"
                         aria-hidden="true">

                        <div class="modal-dialog modal-lg modal-dialog-scrollable">
                            <div class="modal-content">

                                <div class="modal-header">
                                    <h5 class="modal-title fw-bold">
                                        Sửa mã vật lý:
                                        <c:out value="${sku.skuCode}"/>
                                    </h5>
                                    <button type="button" class="btn-close"
                                            data-bs-dismiss="modal"
                                            aria-label="Đóng"></button>
                                </div>

                                <form action="${pageContext.request.contextPath}/product-sku"
                                      method="POST"
                                      class="sku-form">

                                    <input type="hidden" name="action" value="update">
                                    <input type="hidden" name="productId"
                                           value="${product.productId}">
                                    <input type="hidden" name="skuId"
                                           value="${sku.skuId}">

                                    <div class="modal-body">

                                        <div class="mb-3">
                                            <label class="form-label fw-semibold">
                                                Mã vật lý / Serial
                                            </label>
                                            <input type="text" name="skuCode"
                                                   class="form-control" maxlength="100"
                                                   value="<c:out value='${sku.skuCode}'/>"
                                                   required>
                                        </div>


                                        <p>Biến thể #${sku.variantId} · Mã này định danh một chiếc hàng. Giá và tồn kho thuộc biến thể.</p>
                                        <input type="hidden" name="variantId" value="${sku.variantId}">
                                        <input type="hidden" name="oldCode" value="<c:out value='${sku.skuCode}'/>">
                                        <input type="hidden" name="oldActive" value="${sku.active}">
                                        <div class="col-md-6">
                                            <label class="form-label fw-semibold">
                                                Trạng thái
                                            </label>
                                            <select name="isActive" class="form-select">
                                                <option value="true"
                                                        ${sku.active ? 'selected' : ''}>
                                                    Đang kinh doanh
                                                </option>
                                                <option value="false"
                                                        ${not sku.active ? 'selected' : ''}>
                                                    Ngừng kinh doanh
                                                </option>
                                            </select>
                                        </div>
                                    </div>

                                    <div class="modal-footer">
                                        <button type="button" class="btn btn-secondary"
                                                data-bs-dismiss="modal">
                                            Hủy
                                        </button>
                                        <button type="submit" class="btn btn-primary">
                                            Lưu thay đổi
                                        </button>
                                    </div>
                                </form>
                            </div>
                        </div>
                    </div>

                </c:if>
                <!-- =================================== -->
                <!-- MODAL QUẢN LÝ ẢNH SKU             -->
                <!-- =================================== -->

                <c:set var="skuImages"
                       value="${skuImagesBySkuId[sku.skuId]}"/>

                <div class="modal fade"
                     id="imagesModal${sku.skuId}"
                     tabindex="-1"
                     aria-hidden="true">

                    <div class="modal-dialog modal-xl modal-dialog-scrollable">
                        <div class="modal-content">

                            <div class="modal-header">
                                <div>
                                    <h5 class="modal-title fw-bold">
                                        Quản Lý Ảnh SKU
                                    </h5>
                                    <small class="text-muted">
                                        <c:out value="${sku.skuCode}"/>
                                    </small>
                                </div>
                                <button type="button" class="btn-close"
                                        data-bs-dismiss="modal"
                                        aria-label="Đóng"></button>
                            </div>

                            <div class="modal-body">

                                <!-- UPLOAD -->
                                <form action="${pageContext.request.contextPath}/sku-images"
                                      method="POST"
                                      enctype="multipart/form-data"
                                      class="sku-image-upload-form border rounded-3 p-3 mb-4">

                                    <input type="hidden" name="action" value="upload">
                                    <input type="hidden" name="productId"
                                           value="${product.productId}">
                                    <input type="hidden" name="skuId"
                                           value="${sku.skuId}">

                                    <h6 class="fw-bold mb-3">
                                        Upload Ảnh Mới
                                    </h6>

                                    <div class="row g-3 align-items-end">
                                        <div class="col-md-9">
                                            <input type="file" name="skuImages"
                                                   class="form-control sku-image-input"
                                                   accept="image/jpeg,image/png,image/webp"
                                                   multiple required>
                                            <div class="form-text">
                                                Tối đa 10 ảnh/lần, mỗi ảnh tối đa 10MB.
                                            </div>
                                        </div>

                                        <div class="col-md-3">
                                            <button type="submit"
                                                    class="btn btn-primary w-100">
                                                Upload
                                            </button>
                                        </div>
                                    </div>

                                    <div class="sku-upload-preview
                                         d-flex flex-wrap gap-2 mt-3"></div>
                                </form>

                                <h6 class="fw-bold mb-3">
                                    Ảnh Hiện Có (${fn:length(skuImages)})
                                </h6>

                                <c:choose>
                                    <c:when test="${not empty skuImages}">

                                        <div class="alert alert-info small">
                                            Sử dụng nút lên/xuống để thay đổi thứ tự.
                                            Sau đó nhấn <strong>Lưu thứ tự</strong>.
                                        </div>

                                        <div class="sku-image-order-list"
                                             data-sku-id="${sku.skuId}">

                                            <c:forEach items="${skuImages}"
                                                       var="img"
                                                       varStatus="st">

                                                <div class="sku-image-item
                                                     border rounded-3 p-3 mb-2"
                                                     data-image-id="${img.imageId}">

                                                    <div class="d-flex flex-wrap
                                                         align-items-center gap-3">

                                                        <span class="badge bg-light
                                                              text-dark border
                                                              sku-image-position">
                                                            ${st.count}
                                                        </span>

                                                        <img src="${pageContext.request.contextPath}/${img.imageUrl}"
                                                             alt="Ảnh SKU"
                                                             class="img-thumbnail"
                                                             style="width:100px;height:100px;object-fit:cover;">

                                                        <div class="flex-grow-1">
                                                            <div class="fw-semibold">
                                                                Image #${img.imageId}
                                                            </div>

                                                            <c:if test="${img.primary}">
                                                                <span class="badge bg-success-subtle
                                                                      text-success border">
                                                                    <i class="bi bi-star-fill me-1"></i>
                                                                    Ảnh chính
                                                                </span>
                                                            </c:if>

                                                            <div class="small text-muted
                                                                 text-break mt-1">
                                                                <c:out value="${img.imageUrl}"/>
                                                            </div>
                                                        </div>

                                                        <div class="btn-group">
                                                            <button type="button"
                                                                    class="btn btn-outline-secondary move-image-up"
                                                                    title="Lên">
                                                                <i class="bi bi-arrow-up"></i>
                                                            </button>
                                                            <button type="button"
                                                                    class="btn btn-outline-secondary move-image-down"
                                                                    title="Xuống">
                                                                <i class="bi bi-arrow-down"></i>
                                                            </button>
                                                        </div>

                                                        <div class="d-flex flex-wrap gap-2">

                                                            <c:if test="${not img.primary}">
                                                                <form action="${pageContext.request.contextPath}/sku-images"
                                                                      method="POST">
                                                                    <input type="hidden" name="action"
                                                                           value="setPrimary">
                                                                    <input type="hidden" name="productId"
                                                                           value="${product.productId}">
                                                                    <input type="hidden" name="skuId"
                                                                           value="${sku.skuId}">
                                                                    <input type="hidden" name="imageId"
                                                                           value="${img.imageId}">
                                                                    <button type="submit"
                                                                            class="btn btn-sm btn-outline-primary">
                                                                        Đặt ảnh chính
                                                                    </button>
                                                                </form>
                                                            </c:if>

                                                            <form action="${pageContext.request.contextPath}/sku-images"
                                                                  method="POST">
                                                                <input type="hidden" name="action"
                                                                       value="delete">
                                                                <input type="hidden" name="productId"
                                                                       value="${product.productId}">
                                                                <input type="hidden" name="skuId"
                                                                       value="${sku.skuId}">
                                                                <input type="hidden" name="imageId"
                                                                       value="${img.imageId}">
                                                                <button type="submit"
                                                                        class="btn btn-sm btn-outline-danger"
                                                                        onclick="return confirm('Gỡ ảnh này?');">
                                                                    Gỡ ảnh
                                                                </button>
                                                            </form>

                                                        </div>
                                                    </div>
                                                </div>

                                            </c:forEach>
                                        </div>

                                        <!-- LƯU THỨ TỰ -->
                                        <form action="${pageContext.request.contextPath}/sku-images"
                                              method="POST"
                                              class="sku-reorder-form mt-3"
                                              data-sku-id="${sku.skuId}">

                                            <input type="hidden" name="action"
                                                   value="reorder">
                                            <input type="hidden" name="productId"
                                                   value="${product.productId}">
                                            <input type="hidden" name="skuId"
                                                   value="${sku.skuId}">

                                            <div class="reorder-hidden-inputs"></div>

                                            <div class="text-end">
                                                <button type="submit"
                                                        class="btn btn-outline-primary">
                                                    <i class="bi bi-save me-1"></i>
                                                    Lưu thứ tự
                                                </button>
                                            </div>
                                        </form>

                                    </c:when>

                                    <c:otherwise>
                                        <div class="text-center text-muted
                                             bg-light rounded-3 py-5">
                                            <i class="bi bi-image fs-2"></i>
                                            <p class="mb-0 mt-2">
                                                SKU chưa có ảnh riêng.
                                            </p>
                                        </div>
                                    </c:otherwise>
                                </c:choose>

                            </div>

                            <div class="modal-footer">
                                <button type="button"
                                        class="btn btn-secondary"
                                        data-bs-dismiss="modal">
                                    Đóng
                                </button>
                            </div>

                        </div>
                    </div>
                </div>

            </c:forEach>
        </c:if>

    </c:if>
</div>

<script>
    document.addEventListener("DOMContentLoaded", function () {

        // ========================================
        // 1. ĐỊNH DẠNG TIỀN VNĐ
        // ========================================

        function formatMoney(input) {
            const digits = input.value.replace(/\D/g, "");

            input.value = digits === ""
                    ? ""
                    : digits.replace(
                            /\B(?=(\d{3})+(?!\d))/g, "."
                            );
        }

        document.querySelectorAll(".money-input").forEach(
                function (input) {
                    formatMoney(input);

                    input.addEventListener("input", function () {
                        formatMoney(this);
                    });
                }
        );

        // ========================================
        // 2. PREVIEW ẢNH UPLOAD
        // ========================================

        document.querySelectorAll(".sku-image-upload-form")
                .forEach(function (form) {

                    const input = form.querySelector(".sku-image-input");
                    const preview = form.querySelector(".sku-upload-preview");

                    let objectUrls = [];

                    function clearPreview() {
                        objectUrls.forEach(function (url) {
                            URL.revokeObjectURL(url);
                        });

                        objectUrls = [];
                        preview.replaceChildren();
                    }

                    input.addEventListener("change", function () {
                        clearPreview();

                        const files = Array.from(input.files);

                        if (files.length > 10) {
                            alert("Chỉ được upload tối đa 10 ảnh/lần.");
                            input.value = "";
                            return;
                        }

                        const allowed = [
                            "image/jpeg", "image/png", "image/webp"
                        ];

                        for (const file of files) {
                            if (!allowed.includes(file.type)
                                    || file.size > 10 * 1024 * 1024) {

                                alert("Ảnh không hợp lệ hoặc vượt 10MB.");
                                input.value = "";
                                clearPreview();
                                return;
                            }

                            const url = URL.createObjectURL(file);
                            objectUrls.push(url);

                            const image = document.createElement("img");
                            image.src = url;
                            image.alt = "Xem trước ảnh SKU";
                            image.className = "img-thumbnail";
                            image.style.width = "85px";
                            image.style.height = "85px";
                            image.style.objectFit = "cover";

                            preview.appendChild(image);
                        }
                    });

                    form.addEventListener("submit", function (event) {
                        const files = Array.from(input.files);

                        if (!files.length || files.length > 10
                                || files.some(function (file) {
                                    return file.size > 10 * 1024 * 1024
                                            || !["image/jpeg",
                                                "image/png",
                                                "image/webp"].includes(file.type);
                                })) {

                            event.preventDefault();
                            alert("Danh sách ảnh upload không hợp lệ.");
                            return;
                        }

                        if (form.checkValidity()) {
                            const button = form.querySelector(
                                    'button[type="submit"]'
                                    );
                            button.disabled = true;
                            button.textContent = "Đang upload...";
                        }
                    });

                    window.addEventListener("pagehide", clearPreview);
                });

        // ========================================
        // 3. SẮP XẾP ẢNH
        // ========================================

        function refreshPositions(list) {
            const items = list.querySelectorAll(".sku-image-item");

            items.forEach(function (item, index) {

                item.querySelector(".sku-image-position")
                        .textContent = index + 1;

                item.querySelector(".move-image-up")
                        .disabled = index === 0;

                item.querySelector(".move-image-down")
                        .disabled = index === items.length - 1;
            });
        }

        document.querySelectorAll(".sku-image-order-list")
                .forEach(function (list) {

                    refreshPositions(list);

                    list.addEventListener("click", function (event) {

                        const up = event.target.closest(".move-image-up");
                        const down = event.target.closest(".move-image-down");

                        if (!up && !down)
                            return;

                        const item = event.target.closest(".sku-image-item");

                        if (up && item.previousElementSibling) {
                            list.insertBefore(
                                    item, item.previousElementSibling
                                    );
                        }

                        if (down && item.nextElementSibling) {
                            list.insertBefore(
                                    item.nextElementSibling, item
                                    );
                        }

                        refreshPositions(list);
                    });
                });

        // ========================================
        // 4. GỬI THỨ TỰ ẢNH VỀ SERVLET
        // ========================================

        document.querySelectorAll(".sku-reorder-form")
                .forEach(function (form) {

                    form.addEventListener("submit", function (event) {

                        const modal = document.getElementById(
                                "imagesModal" + form.dataset.skuId
                                );

                        const list = modal.querySelector(
                                ".sku-image-order-list"
                                );

                        const container = form.querySelector(
                                ".reorder-hidden-inputs"
                                );

                        if (!list) {
                            event.preventDefault();
                            return;
                        }

                        container.replaceChildren();

                        list.querySelectorAll(".sku-image-item")
                                .forEach(function (item) {

                                    const input = document.createElement("input");
                                    input.type = "hidden";
                                    input.name = "imageIds";
                                    input.value = item.dataset.imageId;

                                    container.appendChild(input);
                                });
                    });
                });

        // ========================================
        // 5. CHẶN SUBMIT SKU TRÙNG
        // ========================================

        document.querySelectorAll(".sku-form")
                .forEach(function (form) {

                    form.addEventListener("submit", function () {

                        if (!form.checkValidity())
                            return;

                        const button = form.querySelector(
                                'button[type="submit"]'
                                );

                        if (button) {
                            button.disabled = true;
                            button.textContent = "Đang lưu...";
                        }
                    });
                });
    });
</script>

<%@include file="/WEB-INF/include/footer.jsp"%>
