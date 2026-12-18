<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">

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
    .inventory-list {
        container-type: inline-size;
    }
    .inventory-list .table-custom tr :is(th, td) {
        padding: 1rem .55rem;
        white-space: normal !important;
        overflow-wrap: anywhere;
    }
    .inventory-list .badge {
        white-space: normal;
        line-height: 1.3;
    }
    .inventory-list .stock-actions {
        display: grid;
        gap: .4rem;
    }
    .inventory-list .stock-edit {
        width: 21rem;
    }
    .inventory-list .stock-edit :is(input, select) {
        min-width: 0;
    }
    @container (max-width: 62rem) {
        .inventory-list :is(table, tbody) {
            display: block;
        }
        .inventory-list thead {
            position: absolute;
            width: 1px;
            height: 1px;
            overflow: hidden;
            clip-path: inset(50%);
        }
        .inventory-list tbody tr {
            display: grid;
            grid-template-columns: repeat(4, minmax(0, 1fr));
            gap: .85rem;
            padding: 1.25rem;
            border-bottom: 1px solid var(--bs-border-color);
        }
        .inventory-list .table-custom tbody td {
            width: auto;
            padding: 0;
            border: 0;
            grid-column: 1 / -1;
        }
        .inventory-list .table-custom tbody td[data-label] {
            grid-column: auto;
            text-align: left !important;
        }
        .inventory-list td[data-label]::before {
            content: attr(data-label);
            display: block;
            color: var(--bs-secondary-color);
            font-size: .85rem;
        }
        .inventory-list .table-custom tbody td:first-child:not([colspan]) {
            grid-column: 1 / 4;
        }
        .inventory-list .table-custom tbody td:nth-child(6) {
            grid-area: 1 / 4;
            text-align: right;
        }
        .inventory-list .stock-actions {
            display: flex;
            flex-wrap: wrap;
        }
    }
    @container (min-width: 42rem) and (max-width: 62rem) {
        .inventory-list .table-custom tbody td.stock-edit {
            grid-column: 1 / 4;
        }
        .inventory-list .table-custom tbody td.stock-edit + td {
            grid-column: 4;
        }
        .inventory-list .stock-edit + td .stock-actions {
            display: grid;
        }
    }
    @container (max-width: 30rem) {
        .inventory-list .table-custom tbody td[data-label] {
            grid-column: span 2;
        }
        .inventory-list .stock-edit form > div {
            flex-wrap: wrap;
        }
        .inventory-list .stock-edit form input[name="note"] {
            flex: 1;
        }
    }
</style>
<c:choose>
<c:when test="${param.screen eq 'history'}"><%@include file="/WEB-INF/inventory/history.jspf"%></c:when>
<c:when test="${param.screen eq 'adjust'}"><%@include file="/WEB-INF/inventory/adjust.jspf"%></c:when>
<c:otherwise>


<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4 management-page-heading">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý tồn kho</h3>
        <p class="text-muted fs-7 mb-0">
            ${canAdjustStock ? 'Nhập, xuất, kiểm kê, xử lý hàng lỗi và xem lịch sử kho.' : 'Xem tồn kho và lịch sử biến động theo từng phiên bản.'}
        </p>
    </div>
    <a href="${fn:escapeXml(stockListUrl)}&amp;screen=history" class="btn btn-primary rounded-3 fw-semibold px-3 py-2 shadow-sm">
        <i class="bi bi-clock-history me-1" aria-hidden="true"></i> Lịch sử kho
    </a>
</div>

<c:if test="${not empty sessionScope.inventorySuccess}">
    <div class="alert alert-success" role="status">
        <c:out value="${sessionScope.inventorySuccess}"/>
    </div>
    <c:remove var="inventorySuccess" scope="session"/>
</c:if>

<c:if test="${not empty sessionScope.inventoryError}">
    <div class="alert alert-danger" role="alert">
        <c:out value="${sessionScope.inventoryError}"/>
    </div>
    <c:remove var="inventoryError" scope="session"/>
</c:if>

<%-- items contains only the current page of filtered variants. --%>
<c:set var="pageStock" value="${0}"/>
<c:set var="pageAvailable" value="${0}"/>
<c:forEach items="${items}" var="stockRow">
    <c:set var="pageStock" value="${pageStock + stockRow.stockQuantity}"/>
    <c:set var="pageAvailable" value="${pageAvailable + stockRow.availableQuantity}"/>
</c:forEach>

<section class="row g-3 mb-4 management-summary" aria-label="Tổng quan tồn kho">
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tổng tồn thực tế</span>
                <span class="badge bg-primary-subtle text-primary rounded-pill">
                    <i class="bi bi-box-seam" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2 d-flex flex-wrap align-items-baseline gap-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${pageStock}" pattern="#,##0"/></span>
                <span class="text-muted fs-7">đơn vị trên trang này</span>
            </div>
        </div>
    </div>
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tồn khả dụng</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-box2-check" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2 d-flex flex-wrap align-items-baseline gap-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${pageAvailable}" pattern="#,##0"/></span>
                <span class="text-success fs-7">đơn vị trên trang này</span>
            </div>
        </div>
    </div>

</section>

<section class="inventory-list card-custom overflow-hidden mb-4" aria-label="Danh sách tồn kho">
    <div class="p-3 p-lg-4 border-bottom">
        <form method="GET" action="${pageContext.request.contextPath}/inventory"
              class="management-filters">

<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" id="inventoryKeyword" class="form-control"
                           name="keyword" maxlength="100" placeholder="Tên sản phẩm hoặc mã SKU"
                           value="${fn:escapeXml(keyword)}"></span></label><label class="management-filter-field"><span>Trạng thái</span><select id="inventoryStatus" class="form-select" name="status">
                    <option value="ALL" ${status eq 'ALL' ? 'selected' : ''}>Tất cả</option>
                    <option value="LOW" ${status eq 'LOW' ? 'selected' : ''}>Sắp hết (1–5)</option>
                    <option value="OUT" ${status eq 'OUT' ? 'selected' : ''}>Hết hàng (0)</option>
                    <option value="DEFECTIVE" ${status eq 'DEFECTIVE' ? 'selected' : ''}>Có hàng lỗi</option>
                </select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/inventory"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
    </div>

    <div class="table-responsive">
        <table class="table table-custom align-middle mb-0">
            <thead>
                <tr>
                    <th scope="col">SẢN PHẨM / PHIÊN BẢN</th>
                    <th scope="col" class="text-end text-nowrap">TỒN THỰC TẾ</th>
                    <th scope="col" class="text-end text-nowrap">GIỮ CHỖ</th>
                    <th scope="col" class="text-end text-nowrap">HÀNG LỖI</th>
                    <th scope="col" class="text-end text-nowrap">KHẢ DỤNG</th>
                    <th scope="col" class="text-nowrap">TRẠNG THÁI</th>

                    <th scope="col" class="text-end text-nowrap">THAO TÁC</th>
                </tr>
            </thead>
            <tbody>
                <c:choose>
                    <c:when test="${not empty items}">
                        <c:forEach items="${items}" var="item">
                            <tr>
                                <td>
                                    <div class="fw-bold text-dark"><c:out value="${item.productName}"/></div>
                                    <div class="small text-muted" style="max-width: 340px; overflow-wrap: anywhere;">
                                        <c:out value="${item.variantLabel}"/>
                                    </div>
                                    <small class="text-muted">Variant #${item.variantId}</small>
                                </td>
                                <td data-label="Tồn thực tế" class="text-end">
                                    <strong class="text-dark">
                                        <fmt:formatNumber value="${item.stockQuantity}" pattern="#,##0"/>
                                    </strong>
                                </td>
                                <td data-label="Giữ chỗ" class="text-end">
                                    <span class="fw-semibold ${item.reservedQuantity gt 0 ? 'text-warning-emphasis' : 'text-muted'}">
                                        <fmt:formatNumber value="${item.reservedQuantity}" pattern="#,##0"/>
                                    </span>
                                </td>
                                <td data-label="Hàng lỗi" class="text-end">
                                    <strong class="${item.defectiveQuantity gt 0 ? 'text-danger' : 'text-muted'}">
                                        <fmt:formatNumber value="${item.defectiveQuantity}" pattern="#,##0"/>
                                    </strong>
                                </td>
                                <td data-label="Khả dụng" class="text-end">
                                    <strong class="${item.availableQuantity eq 0 ? 'text-danger' : 'text-success'}">
                                        <fmt:formatNumber value="${item.availableQuantity}" pattern="#,##0"/>
                                    </strong>
                                </td>
                                <td class="text-nowrap">
                                    <c:choose>
                                        <c:when test="${not item.editable}">
                                            <span class="badge rounded-pill bg-secondary-subtle text-secondary border border-secondary-subtle">
                                                Ngừng kinh doanh
                                            </span>
                                        </c:when>
                                        <c:when test="${item.availableQuantity eq 0}">
                                            <span class="badge rounded-pill bg-danger-subtle text-danger border border-danger-subtle">
                                                Hết hàng
                                            </span>
                                        </c:when>
                                        <c:when test="${item.availableQuantity le 5}">
                                            <span class="badge rounded-pill bg-warning-subtle text-warning-emphasis border border-warning-subtle">
                                                Sắp hết
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge rounded-pill bg-success-subtle text-success border border-success-subtle">
                                                Còn hàng
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>

                                <td class="text-end text-nowrap">
                                    <div class="stock-actions">
<c:if test="${canAdjustStock and item.editable and sessionScope.loggedInUser.admin}"><a class="management-action" href="${fn:escapeXml(stockListUrl)}&amp;screen=adjust&amp;itemId=${item.variantId}" title="Điều chỉnh tồn kho" aria-label="Điều chỉnh tồn kho" ><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Điều chỉnh tồn kho</span></a></c:if>
                                        <a class="btn btn-sm btn-light text-secondary border rounded-2 management-action"
                                           href="${fn:escapeXml(stockListUrl)}&amp;screen=history&amp;historyVariantId=${item.variantId}"
                                           title="Xem lịch sử kho" aria-label="Xem lịch sử kho"><i class="bi bi-clock-history" aria-hidden="true"></i><span class="visually-hidden">Xem lịch sử kho</span></a>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                    </c:when>
                    <c:otherwise>
                        <tr>
                            <td colspan="7" class="text-center py-5">
                                <i class="bi bi-box-seam fs-1 text-secondary" aria-hidden="true"></i>
                                <p class="fw-medium mt-2 mb-0">Không tìm thấy phiên bản phù hợp.</p>
                            </td>
                        </tr>
                    </c:otherwise>
                </c:choose>
            </tbody>
        </table>
    </div>

    <div class="p-3 border-top bg-white d-flex justify-content-between align-items-center flex-wrap gap-2">
        <span class="text-muted fs-7">
            Tìm thấy <strong><fmt:formatNumber value="${totalItems}" pattern="#,##0"/></strong> phiên bản
        </span>
        <nav class="d-flex align-items-center gap-2" aria-label="Trang danh sách tồn kho">
            <c:if test="${pageNumber gt 1}">
                <a class="btn btn-sm btn-light border" href="${fn:escapeXml(prevPageUrl)}">
                    <i class="bi bi-chevron-left" aria-hidden="true"></i> Trang trước
                </a>
            </c:if>
            <span class="text-muted small">Trang ${pageNumber} / ${totalPages}</span>
            <c:if test="${pageNumber lt totalPages}">
                <a class="btn btn-sm btn-light border" href="${fn:escapeXml(nextPageUrl)}">
                    Trang sau <i class="bi bi-chevron-right" aria-hidden="true"></i>
                </a>
            </c:if>
        </nav>
    </div>
</section>



</c:otherwise>
</c:choose>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
