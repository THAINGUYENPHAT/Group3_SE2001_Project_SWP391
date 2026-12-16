<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="prevPageUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber - 1}"/>
</c:url>

<c:url var="nextPageUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber + 1}"/>
</c:url>

<c:url var="stockListUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber}"/>
</c:url>

<style>

    .inventory-page {
        background: #f8fafc;
        min-height: 100vh;
        padding: 25px 0 50px;
    }

    .inventory-title {
        color: #142b4a;
        font-weight: 800;
        font-size: 28px;
    }

    .inventory-panel {
        background: #fff;
        border: 1px solid #e2e8f0;
        border-radius: 14px;
        overflow: hidden;
    }

    .inventory-panel-header {
        padding: 20px;
        border-bottom: 1px solid #e2e8f0;
    }

    .inventory-table {
        margin-bottom: 0;
    }

    .inventory-table th {
        background: #f1f5f9;
        color: #475569;
        white-space: nowrap;
        padding: 14px;
    }

    .inventory-table td {
        padding: 14px;
        vertical-align: middle;
    }

    .inventory-product {
        font-weight: 700;
        color: #1e293b;
    }

    .inventory-variant {
        font-size: 13px;
        color: #64748b;
        max-width: 320px;
        overflow-wrap: anywhere;
    }

    .inventory-form {
        display: flex;
        flex-wrap: wrap;
        gap: 6px;
        min-width: 260px;
    }

    .inventory-form select {
        width: 180px;
    }

    .inventory-form input[type=number] {
        width: 90px;
    }

    .inventory-form input[name=note] {
        width: 180px;
    }

    .inventory-history td {
        vertical-align: middle;
    }

    .inventory-positive {
        color: #16a34a;
        font-weight: 700;
    }

    .inventory-negative {
        color: #dc2626;
        font-weight: 700;
    }

</style>

<div class="inventory-page">

    <div class="container-fluid px-3 px-lg-4">

        <!-- BREADCRUMB -->

        <nav aria-label="breadcrumb" class="mb-3">

            <ol class="breadcrumb small">


                <li class="breadcrumb-item active">

                    Quản lý tồn kho

                </li>

            </ol>

        </nav>

        <!-- TITLE -->

        <div class="d-flex justify-content-between
             align-items-start flex-wrap gap-3 mb-4">

            <div>

                <h1 class="inventory-title">

                    <i class="bi bi-box-seam text-primary me-2"></i>

                    Quản lý tồn kho phiên bản

                </h1>

                <p class="text-muted mb-0">

                    ${canAdjustStock ? 'Nhập, xuất, kiểm kê, xử lý hàng lỗi và xem lịch sử kho.' : 'Xem tồn kho và lịch sử biến động theo từng phiên bản.'}

                </p>

            </div>

            <a class="btn btn-outline-primary"
               href="${pageContext.request.contextPath}/product?view=list">

                <i class="bi bi-arrow-left me-1"></i>

                Quản lý sản phẩm

            </a>

        </div>

        <!-- SUCCESS MESSAGE -->

        <c:if test="${not empty sessionScope.inventorySuccess}">

            <div class="alert alert-success" role="status">

                <c:out value="${sessionScope.inventorySuccess}"/>

            </div>

            <c:remove var="inventorySuccess" scope="session"/>

        </c:if>

        <!-- ERROR MESSAGE -->

        <c:if test="${not empty sessionScope.inventoryError}">

            <div class="alert alert-danger" role="alert">

                <c:out value="${sessionScope.inventoryError}"/>

            </div>

            <c:remove var="inventoryError" scope="session"/>

        </c:if>

        <!-- INVENTORY LIST -->

        <section class="inventory-panel mb-4">

            <!-- SEARCH AND FILTER -->

            <div class="inventory-panel-header">

                <form method="GET"
                      action="${pageContext.request.contextPath}/inventory"
                      class="row g-2 align-items-end">

                    <div class="col-12 col-md-6">

                        <label for="inventoryKeyword"
                               class="form-label fw-semibold">

                            Tìm sản phẩm hoặc SKU

                        </label>

                        <input type="search"
                               id="inventoryKeyword"
                               class="form-control"
                               name="keyword"
                               maxlength="100"
                               placeholder="Tên sản phẩm hoặc mã SKU"
                               value="${fn:escapeXml(keyword)}">

                    </div>

                    <div class="col-7 col-md-3">

                        <label for="inventoryStatus"
                               class="form-label fw-semibold">

                            Trạng thái kho

                        </label>

                        <select id="inventoryStatus"
                                class="form-select"
                                name="status">

                            <option value="ALL"
                                    ${status eq 'ALL' ? 'selected' : ''}>

                                Tất cả

                            </option>

                            <option value="LOW"
                                    ${status eq 'LOW' ? 'selected' : ''}>

                                Sắp hết (1–5)

                            </option>

                            <option value="OUT"
                                    ${status eq 'OUT' ? 'selected' : ''}>

                                Hết hàng (0)

                            </option>

                            <option value="DEFECTIVE" ${status eq 'DEFECTIVE' ? 'selected' : ''}>Có hàng lỗi</option>
                        </select>

                    </div>

                    <div class="col-5 col-md-3">

                        <button type="submit"
                                class="btn btn-primary w-100">

                            <i class="bi bi-search me-1"></i>

                            Tìm kiếm

                        </button>

                    </div>

                </form>

            </div>

            <!-- TOTAL ITEMS -->

            <div class="px-4 py-3 d-flex
                 justify-content-between flex-wrap gap-2">

                <span class="text-muted">

                    Tìm thấy

                    <strong>${totalItems}</strong>

                    phiên bản

                </span>

                <span class="text-muted">

                    Trang ${pageNumber} / ${totalPages}

                </span>

            </div>

            <!-- INVENTORY TABLE -->

            <div class="table-responsive">

                <table class="table table-hover inventory-table">

                    <thead>

                        <tr>

                            <th>Sản phẩm / Phiên bản</th>

                            <th>Tồn thực tế</th>

                            <th>Giữ chỗ</th>

                            <th>Hàng lỗi</th>
                            <th>Khả dụng</th>

                            <th>Trạng thái</th>

                            <c:if test="${canAdjustStock}">
                                <th>Điều chỉnh kho</th>
                                </c:if>

                        </tr>

                    </thead>

                    <tbody>

                        <c:choose>

                            <c:when test="${not empty items}">

                                <c:forEach items="${items}" var="item">

                                    <tr>

                                        <!-- PRODUCT AND VARIANT -->

                                        <td>

                                            <div class="inventory-product">

                                                <c:out value="${item.productName}"/>

                                            </div>

                                            <div class="inventory-variant">

                                                <c:out value="${item.variantLabel}"/>

                                            </div>

                                            <small class="text-muted">

                                                Variant #${item.variantId}

                                            </small>

                                            <br>

                                            <a class="small"
                                               href="${pageContext.request.contextPath}/product-sku?productId=${item.productId}">

                                                Xem quản lý SKU
                                            </a>
                                            <span class="text-muted mx-1">·</span>
                                            <a class="small" href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${item.variantId}#stockHistory">
                                                Lịch sử kho
                                            </a>

                                        </td>

                                        <!-- PHYSICAL STOCK -->

                                        <td>

                                            <strong class="fs-5">

                                                <fmt:formatNumber
                                                    value="${item.stockQuantity}"
                                                    pattern="#,##0"/>

                                            </strong>

                                        </td>

                                        <!-- RESERVED STOCK -->

                                        <td>

                                            <strong class="text-warning">

                                                <fmt:formatNumber
                                                    value="${item.reservedQuantity}"
                                                    pattern="#,##0"/>

                                            </strong>

                                        </td>

                                        <td>
                                            <strong class="${item.defectiveQuantity gt 0 ? 'text-danger' : 'text-muted'}">
                                                <fmt:formatNumber value="${item.defectiveQuantity}" pattern="#,##0"/>
                                            </strong>
                                        </td>

                                        <!-- AVAILABLE STOCK -->

                                        <td>

                                            <strong class="${item.availableQuantity eq 0
                                                             ? 'text-danger'
                                                             : 'text-success'}">

                                                <fmt:formatNumber
                                                    value="${item.availableQuantity}"
                                                    pattern="#,##0"/>

                                            </strong>

                                        </td>

                                        <!-- STOCK STATUS -->

                                        <td>

                                            <c:choose>

                                                <c:when test="${not item.editable}">

                                                    <span class="badge bg-secondary">

                                                        Ngừng kinh doanh

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.availableQuantity eq 0}">

                                                    <span class="badge bg-danger">

                                                        Hết hàng

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.availableQuantity le 5}">

                                                    <span class="badge bg-warning text-dark">

                                                        Sắp hết

                                                    </span>

                                                </c:when>

                                                <c:otherwise>

                                                    <span class="badge bg-success">

                                                        Còn hàng

                                                    </span>

                                                </c:otherwise>

                                            </c:choose>

                                        </td>

                                        <c:if test="${canAdjustStock}">
                                            <!-- STOCK UPDATE FORM -->

                                            <td>

                                                <c:choose>

                                                    <c:when test="${item.editable and sessionScope.loggedInUser.admin}">

                                                        <form method="POST"
                                                              class="inventory-form"
                                                              action="${fn:escapeXml(stockListUrl)}">

                                                            <input type="hidden"
                                                                   name="csrfToken"
                                                                   value="${fn:escapeXml(csrfToken)}">

                                                            <input type="hidden"
                                                                   name="variantId"
                                                                   value="${item.variantId}">

                                                            <input type="hidden" name="stockVersion"
                                                                   value="${item.stockVersion}">
                                                            <select name="action"
                                                                    class="form-select form-select-sm"
                                                                    aria-label="Thao tác tồn kho"
                                                                    required>

                                                                <option value="IN">

                                                                    Nhập thêm

                                                                </option>

                                                                <option value="OUT">

                                                                    Xuất kho

                                                                </option>

                                                                <option value="SET">

                                                                    Kiểm kê

                                                                </option>

                                                                <option value="MARK_DEFECTIVE">Chuyển sang hàng lỗi</option>
                                                                <option value="RESTORE_DEFECTIVE">Khôi phục hàng lỗi</option>
                                                                <option value="SUPPLIER_RETURN">Trả nhà cung cấp</option>
                                                            </select>

                                                            <input name="quantity"
                                                                   type="number"
                                                                   class="form-control form-control-sm"
                                                                   min="0"
                                                                   max="2147483647"
                                                                   step="1"
                                                                   value="1"
                                                                   aria-label="Số lượng"
                                                                   required>

                                                            <input name="note"
                                                                   type="text"
                                                                   class="form-control form-control-sm"
                                                                   maxlength="500"
                                                                   placeholder="Nhập lý do"
                                                                   aria-label="Lý do"
                                                                   required>

                                                            <button type="submit"
                                                                    class="btn btn-sm btn-primary">

                                                                Lưu

                                                            </button>

                                                        </form>

                                                        <small class="text-muted">

                                                            Kiểm kê đặt lại tổng tồn thực tế. Chỉ hàng lỗi được trả nhà cung cấp.

                                                        </small>

                                                    </c:when>

                                                    <c:otherwise>

                                                        <small class="text-muted">

                                                            ${sessionScope.loggedInUser.admin ? 'Không thể chỉnh khi ngừng bán.' : 'Chỉ xem — liên hệ Admin để điều chỉnh.'}

                                                        </small>

                                                    </c:otherwise>

                                                </c:choose>

                                            </td>

                                        </c:if>
                                    </tr>

                                </c:forEach>

                            </c:when>

                            <c:otherwise>

                                <tr>

                                    <td colspan="${canAdjustStock ? 7 : 6}"
                                        class="text-center text-muted py-5">

                                        Không tìm thấy phiên bản phù hợp.

                                    </td>

                                </tr>

                            </c:otherwise>

                        </c:choose>

                    </tbody>

                </table>

            </div>

            <!-- PAGINATION -->

            <div class="d-flex justify-content-end
                 align-items-center gap-2 px-4 py-3 border-top">

                <c:if test="${pageNumber gt 1}">

                    <a class="btn btn-outline-secondary btn-sm"
                       href="${fn:escapeXml(prevPageUrl)}">

                        Trang trước

                    </a>

                </c:if>

                <span class="text-muted small">

                    ${pageNumber} / ${totalPages}

                </span>

                <c:if test="${pageNumber lt totalPages}">

                    <a class="btn btn-outline-secondary btn-sm"
                       href="${fn:escapeXml(nextPageUrl)}">

                        Trang sau

                    </a>

                </c:if>

            </div>

        </section>

        <!-- INVENTORY HISTORY -->

        <section class="inventory-panel" id="stockHistory" style="scroll-margin-top: 6rem">
            <div class="inventory-panel-header">
                <c:choose>
                    <c:when test="${not empty historyVariantId}">
                        <h2 class="h5 fw-bold mb-1">Lịch sử kho · Variant #${historyVariantId}</h2>
                        <p class="text-muted mb-1"><c:out value="${historyProduct}"/></p>
                    </c:when>
                    <c:otherwise>
                        <h2 class="h5 fw-bold mb-1">Lịch sử biến động kho gần đây</h2>
                    </c:otherwise>
                </c:choose>
                <c:if test="${not empty historyVariantId or historyUnavailable or historyFailed}">
                    <a href="${fn:escapeXml(stockListUrl)}">Trở về danh sách tồn kho</a>
                </c:if>
            </div>
            <c:choose>
                <c:when test="${historyFailed}">
                    <div class="alert alert-danger" role="alert">
                        Không thể tải lịch sử kho. Vui lòng tải lại trang để thử lại.
                    </div>
                </c:when>
                <c:when test="${historyUnavailable}">
                    <div class="alert alert-warning" role="alert">Phiên bản không tồn tại. Vui lòng chọn lại trong danh sách.</div>
                </c:when>
                <c:otherwise>
                    <div class="table-responsive">

                        <table class="table table-striped inventory-history mb-0">

                            <thead>

                                <tr>

                                    <th>Thời gian</th>

                                    <th>Phiên bản</th>

                                    <th>Loại</th>

                                    <th>Thay đổi tồn thực tế</th>

                                    <th>Số lượng trước → sau</th>

                                    <th>Nhân viên</th>

                                    <th>Ghi chú</th>

                                </tr>

                            </thead>

                            <tbody>

                                <c:choose>

                                    <c:when test="${not empty movements}">

                                        <c:forEach items="${movements}" var="m">

                                            <tr>

                                                <td class="text-nowrap">

                                                    <fmt:formatDate
                                                        value="${m.createdAt}"
                                                        pattern="dd/MM/yyyy HH:mm:ss"/>

                                                </td>

                                                <td>

                                                    <strong>

                                                        Variant #${m.variantId}

                                                    </strong>

                                                    <div class="small text-muted">

                                                        <c:out value="${m.productName}"/>

                                                    </div>

                                                </td>

                                                <td>

                                                    <c:out value="${m.movementTypeName}"/>

                                                </td>

                                                <td>

                                                    <span class="${m.quantityDelta ge 0
                                                                   ? 'inventory-positive'
                                                                   : 'inventory-negative'}">

                                                        <c:if test="${m.quantityDelta gt 0}">+</c:if>

                                                        <c:out value="${m.quantityDelta}"/>

                                                    </span>

                                                </td>

                                                <td>

                                                    <div class="text-nowrap">Thực tế ${m.quantityBefore} → ${m.quantityAfter}</div>
                                                    <c:if test="${m.reservedBefore ne null and m.reservedAfter ne null}">
                                                        <div class="small text-nowrap">Giữ chỗ ${m.reservedBefore} → ${m.reservedAfter}</div>
                                                    </c:if>
                                                    <c:if test="${m.defectiveBefore ne null and m.defectiveAfter ne null}">
                                                        <div class="small text-nowrap">Hàng lỗi ${m.defectiveBefore} → ${m.defectiveAfter}</div>
                                                    </c:if>
                                                    <c:if test="${m.availableBefore ne null and m.availableAfter ne null}">
                                                        <div class="small text-nowrap">Khả dụng ${m.availableBefore} → ${m.availableAfter}</div>
                                                    </c:if>
                                                </td>

                                                <td>

                                                    <c:out value="${m.actorName}"
                                                           default="Không ghi nhận"/>

                                                </td>

                                                <td style="max-width: 280px;
                                                    overflow-wrap: anywhere;">

                                                    <c:out value="${m.note}"/>

                                                </td>

                                            </tr>

                                        </c:forEach>

                                    </c:when>

                                    <c:otherwise>

                                        <tr>

                                            <td colspan="7"
                                                class="text-center text-muted py-4">

                                                ${historyPage gt 1 ? 'Không còn biến động trên trang này.' : 'Chưa có lịch sử biến động tồn kho.'}

                                            </td>

                                        </tr>

                                    </c:otherwise>

                                </c:choose>

                            </tbody>

                        </table>

                    </div>

                    <c:if test="${not empty historyVariantId and (historyPage gt 1 or moreHistory)}">
                        <nav class="d-flex align-items-center justify-content-end gap-3 p-3" aria-label="Trang lịch sử kho">
                            <c:if test="${historyPage gt 1}">
                                <a href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${historyVariantId}&amp;historyPage=${historyPage - 1}#stockHistory">Trang trước</a>
                            </c:if>
                            <span>Trang ${historyPage}</span>
                            <c:if test="${moreHistory}">
                                <a href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${historyVariantId}&amp;historyPage=${historyPage + 1}#stockHistory">Trang sau</a>
                            </c:if>
                        </nav>
                    </c:if>
                </c:otherwise>
            </c:choose>
        </section>

    </div>

</div>

<%@include file="/WEB-INF/include/footer.jsp"%>

