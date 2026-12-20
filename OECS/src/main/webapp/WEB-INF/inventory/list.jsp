<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="stockListUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
</c:url>

<c:set var="baseUrl" value="${fn:escapeXml(stockListUrl)}"/>
<c:set var="stockListUrl" value="${stockListUrl}&page=${pageNumber}"/>
<c:set var="back" value="${fn:escapeXml(stockListUrl)}"/>

<style>
    #inv {
        --blue: #4465df;
        color: #172033;
        min-width: 0;
    }

    #inv .line {
        display: flex;
        align-items: center;
        gap: 12px;
        flex-wrap: wrap;
    }

    #inv .box {
        background: #fff;
        border: 1px solid #dce2ec;
        border-radius: 12px;
        overflow: hidden;
    }

    #inv .gridrow {
        display: grid;
        grid-template-columns: minmax(260px, 2.7fr)
            repeat(4, minmax(0, 1fr));
        align-items: center;
        text-align: center;
        padding: 13px 20px;
        gap: 8px;
    }

    #inv .head {
        font-weight: 600;
        background: #f6f8fc;
    }

    #inv details {
        border-top: 1px solid #e3e7ee;
    }

    #inv summary {
        cursor: pointer;
        list-style: none;
        font-size: 1.05rem;
        transition: background-color .2s ease;
    }

    #inv summary::-webkit-details-marker {
        display: none;
    }

    #inv summary:hover {
        background: #f8faff;
    }

    #inv .name {
        display: flex;
        align-items: center;
        gap: 14px;
        text-align: left;
        overflow-wrap: anywhere;
    }

    #inv summary .name::before {
        content: "";
        width: 10px;
        height: 10px;
        border-right: 2px solid;
        border-bottom: 2px solid;
        transform: rotate(-45deg);
        transition: transform .2s ease;
        flex: none;
    }

    #inv details[open] summary .name::before {
        transform: rotate(45deg);
    }

    #inv img {
        width: 46px;
        height: 58px;
        object-fit: contain;
        flex: none;
    }

    #inv .panel {
        margin: 0 16px 16px;
        background: #eaf2ff;
        border-left: 4px solid var(--blue);
        padding: 16px;
        border-radius: 9px;
    }

    #inv .filters label {
        flex: 1 1 150px;
        min-width: 0;
    }

    #inv .filters select {
        background-color: white;
        min-height: 40px;
    }

    #inv .result {
        background: white;
        border-radius: 8px;
        padding: 12px 16px;
        margin-top: 10px;
        overflow-wrap: anywhere;
    }

    #inv .result:hover {
        box-shadow: 0 2px 8px rgba(30, 65, 130, .08);
    }

    #inv [hidden] {
        display: none !important;
    }

    #inv .qty {
        color: #168344;
        font-weight: 700;
    }

    #inv .btn {
        white-space: nowrap;
    }

    #inv .heading {
        font-size: clamp(24px, 3vw, 32px);
        font-weight: 700;
        margin: 0;
    }

    #inv .reset {
        text-decoration: none;
    }

    #inv .reset:hover {
        text-decoration: underline;
    }

    @media (max-width: 1050px) {

        #inv .head {
            display: none;
        }

        #inv summary.gridrow {
            grid-template-columns: repeat(4, 1fr);
            padding: 12px;
            font-size: .95rem;
        }

        #inv .name {
            grid-column: 1 / -1;
        }

        #inv summary [data-title]::before {
            content: attr(data-title);
            display: block;
            font-size: .76rem;
            font-weight: 400;
            color: #627085;
        }

        #inv .panel {
            padding: 10px;
            margin: 0 6px 10px;
        }

        #inv .result {
            padding: 10px;
        }
    }
</style>

<div id="inv" class="management-screen" data-turbo="false">

    <c:choose>

        <%-- LOAD ERROR --%>
        <c:when test="${loadFailed}">

            <div class="alert alert-danger">

                Không thể tải dữ liệu kho.

                <button type="button"
                        class="btn btn-light ms-2"
                        onclick="location.reload()">

                    <i class="bi bi-arrow-clockwise"></i>
                    Thử lại

                </button>

            </div>

        </c:when>

        <%-- STOCK HISTORY --%>
        <c:when test="${param.screen eq 'history'}">

            <a href="${back}"
               class="btn btn-outline-secondary mb-3">

                <i class="bi bi-arrow-left"></i>
                Quay lại kho

            </a>

            <%@include file="/WEB-INF/inventory/history.jspf"%>

        </c:when>

        <%-- STOCK ADJUSTMENT --%>
        <c:when test="${param.screen eq 'adjust'}">

            <%@include file="/WEB-INF/inventory/adjust.jspf"%>

        </c:when>

        <%-- INVENTORY LIST --%>
        <c:otherwise>

            <%-- PAGE HEADER --%>
            <div class="line justify-content-between mb-4">

                <h1 class="heading">
                    Quản lý tồn kho
                </h1>

                <a class="btn btn-primary rounded-3 px-3 py-2"
                   href="${back}&amp;screen=history">

                    <i class="bi bi-clock-history me-1"></i>
                    Lịch sử kho

                </a>

            </div>

            <%-- SUCCESS MESSAGE --%>
            <c:if test="${not empty sessionScope.inventorySuccess}">

                <div class="alert alert-success" role="status">

                    <i class="bi bi-check-circle me-1"></i>

                    <c:out value="${sessionScope.inventorySuccess}"/>

                </div>

                <c:remove var="inventorySuccess" scope="session"/>

            </c:if>

            <%-- ERROR MESSAGE --%>
            <c:if test="${not empty sessionScope.inventoryError}">

                <div class="alert alert-danger" role="alert">

                    <i class="bi bi-exclamation-circle me-1"></i>

                    <c:out value="${sessionScope.inventoryError}"/>

                </div>

                <c:remove var="inventoryError" scope="session"/>

            </c:if>

            <%-- INVENTORY SUMMARY --%>
            <section class="row g-3 mb-4 management-summary"
                     aria-label="Tổng quan toàn kho">

                <%-- TOTAL STOCK --%>
                <div class="col-12 col-md-4">

                    <div class="stat-card h-100">

                        <div class="d-flex justify-content-between align-items-center">

                            <span class="text-muted fs-7 fw-medium">
                                Tổng kho
                            </span>

                            <span class="badge bg-primary-subtle text-primary rounded-pill">

                                <i class="bi bi-box-seam"
                                   aria-hidden="true"></i>

                            </span>

                        </div>

                        <div class="mt-2">

                            <span class="fs-3 fw-bold text-dark">

                                <fmt:formatNumber value="${warehouse.stock}"
                                                  pattern="#,##0"/>

                            </span>

                            <span class="text-muted fs-7 ms-2">
                                đơn vị trong kho
                            </span>

                        </div>

                    </div>

                </div>

                <%-- DEFECTIVE STOCK --%>
                <div class="col-12 col-md-4">

                    <div class="stat-card h-100">

                        <div class="d-flex justify-content-between align-items-center">

                            <span class="text-muted fs-7 fw-medium">
                                Hàng lỗi
                            </span>

                            <span class="badge bg-danger-subtle text-danger rounded-pill">

                                <i class="bi bi-exclamation-triangle"
                                   aria-hidden="true"></i>

                            </span>

                        </div>

                        <div class="mt-2">

                            <span class="fs-3 fw-bold text-dark">

                                <fmt:formatNumber value="${warehouse.defective}"
                                                  pattern="#,##0"/>

                            </span>

                            <span class="text-danger fs-7 ms-2">
                                đơn vị bị lỗi
                            </span>

                        </div>

                    </div>

                </div>

                <%-- AVAILABLE STOCK --%>
                <div class="col-12 col-md-4">

                    <div class="stat-card h-100">

                        <div class="d-flex justify-content-between align-items-center">

                            <span class="text-muted fs-7 fw-medium">
                                Khả dụng
                            </span>

                            <span class="badge bg-success-subtle text-success rounded-pill">

                                <i class="bi bi-check-circle"
                                   aria-hidden="true"></i>

                            </span>

                        </div>

                        <div class="mt-2">

                            <span class="fs-3 fw-bold text-dark">

                                <fmt:formatNumber value="${warehouse.available}"
                                                  pattern="#,##0"/>

                            </span>

                            <span class="text-success fs-7 ms-2">
                                đơn vị khả dụng
                            </span>

                        </div>

                    </div>

                </div>

            </section>

            <%-- SEARCH AND FILTER --%>
            <form class="line mb-4"
                  method="get"
                  action="${pageContext.request.contextPath}/inventory">

                <input class="form-control"
                       type="search"
                       name="keyword"
                       maxlength="100"
                       style="flex: 1 1 260px; max-width: 480px;"
                       placeholder="Tên sản phẩm hoặc mã SKU"
                       aria-label="Tên sản phẩm hoặc mã SKU"
                       value="${fn:escapeXml(keyword)}">

                <select class="form-select w-auto"
                        name="status"
                        aria-label="Trạng thái kho">

                    <option value="ALL">
                        Tất cả trạng thái
                    </option>

                    <option value="LOW"
                            ${status eq 'LOW' ? 'selected' : ''}>
                        Sắp hết (1–5)
                    </option>

                    <option value="OUT"
                            ${status eq 'OUT' ? 'selected' : ''}>
                        Hết hàng
                    </option>

                    <option value="DEFECTIVE"
                            ${status eq 'DEFECTIVE' ? 'selected' : ''}>
                        Có hàng lỗi
                    </option>

                </select>

                <button type="submit"
                        class="btn btn-primary px-4">

                    <i class="bi bi-funnel me-1"></i>
                    Lọc

                </button>

                <c:if test="${not empty keyword or status ne 'ALL'}">

                    <a href="${pageContext.request.contextPath}/inventory"
                       class="text-decoration-none">

                        <i class="bi bi-arrow-counterclockwise"></i>
                        Xóa bộ lọc

                    </a>

                    <small class="text-muted">
                        Bảng bên dưới chỉ hiển thị các phiên bản khớp bộ lọc.
                    </small>

                </c:if>

            </form>

            <%-- PRODUCT INVENTORY TABLE --%>
            <div class="box">

                <div class="gridrow head">

                    <span class="text-start ps-4">
                        Sản phẩm
                    </span>

                    <span>Phiên bản</span>

                    <span>Tồn thực tế</span>

                    <span>Hàng lỗi</span>

                    <span>Khả dụng</span>

                </div>

                <%-- EMPTY RESULT --%>
                <c:if test="${empty groups}">

                    <div class="p-5 text-center text-muted">

                        <i class="bi bi-box-seam fs-2"></i>

                        <p class="mt-3 mb-0">
                            Không tìm thấy sản phẩm phù hợp.
                        </p>

                    </div>

                </c:if>

                <%-- GROUP BY PRODUCT --%>
                <c:forEach items="${groups}" var="g">

                    <c:set var="stock" value="${0}"/>
                    <c:set var="bad" value="${0}"/>
                    <c:set var="avail" value="${0}"/>

                    <%-- CALCULATE PRODUCT TOTALS --%>
                    <c:forEach items="${g.value}" var="v">

                        <c:set var="stock"
                               value="${stock + v.stockQuantity}"/>

                        <c:set var="bad"
                               value="${bad + v.defectiveQuantity}"/>

                        <c:set var="avail"
                               value="${avail + v.availableQuantity}"/>

                    </c:forEach>

                    <c:set var="pic" value="${images[g.key]}"/>

                    <details ${autoOpen ? 'open' : ''}>

                        <%-- PRODUCT ROW --%>
                        <summary class="gridrow">

                            <strong class="name">

                                <c:if test="${not empty pic}">

                                    <img loading="lazy"
                                         alt=""
                                         src="${pageContext.request.contextPath}/${fn:escapeXml(pic)}"
                                         onerror="this.hidden=true">

                                </c:if>

                                <c:out value="${g.value[0].productName}"/>

                            </strong>

                            <span data-title="Phiên bản">
                                ${fn:length(g.value)}
                            </span>

                            <span data-title="Thực tế">
                                ${stock}
                            </span>

                            <span data-title="Hàng lỗi"
                                  class="${bad gt 0 ? 'text-danger fw-semibold' : ''}">
                                ${bad}
                            </span>

                            <span data-title="Khả dụng"
                                  class="qty">
                                ${avail}
                            </span>

                        </summary>

                        <%-- EXPANDED VARIANT PANEL --%>
                        <div class="panel">

                            <div class="line justify-content-between">

                                <strong>Lọc phiên bản</strong>

                                <span class="count"
                                      aria-live="polite">
                                </span>

                            </div>

                            <%-- DYNAMIC ATTRIBUTE FILTERS --%>
                            <div class="filters line align-items-end mt-2">

                                <button type="button"
                                        class="btn btn-link reset">

                                    Đặt lại

                                </button>

                            </div>

                            <%-- VARIANT RESULTS --%>
                            <c:forEach items="${g.value}" var="v">

                                <div class="result line"
                                     data-id="${v.variantId}">

                                    <div class="flex-grow-1">

                                        <%-- ATTRIBUTES --%>
                                        <strong>

                                            <c:forEach items="${attrs[v.variantId]}"
                                                       var="a"
                                                       varStatus="loop">

                                                ${loop.first ? '' : ' · '}

                                                <span data-attr="${fn:escapeXml(a.key)}"
                                                      data-val="${fn:escapeXml(a.value)}">

                                                    <c:out value="${a.key}"/>
                                                    <c:out value="${a.value}"/>

                                                </span>

                                            </c:forEach>

                                            <c:if test="${empty attrs[v.variantId]}">

                                                Phiên bản tiêu chuẩn

                                            </c:if>

                                        </strong>

                                        <small class="text-muted ms-1">

                                            #${v.variantId}

                                        </small>

                                        <%-- STOCK INFORMATION --%>
                                        <div class="mt-1">

                                            Thực tế

                                            <strong>
                                                ${v.stockQuantity}
                                            </strong>

                                            · Hàng lỗi

                                            <strong class="${v.defectiveQuantity gt 0
                                                             ? 'text-danger' : ''}">

                                                ${v.defectiveQuantity}

                                            </strong>

                                            · Khả dụng

                                            <strong class="qty">
                                                ${v.availableQuantity}
                                            </strong>

                                        </div>

                                        <%-- VARIANT STATUS --%>
                                        <c:choose>

                                            <c:when test="${not v.editable}">

                                                <small class="text-muted">
                                                    Chỉ xem
                                                </small>

                                            </c:when>

                                            <c:when test="${v.outOfStock}">

                                                <small class="text-danger fw-semibold">
                                                    Hết hàng
                                                </small>

                                            </c:when>

                                            <c:when test="${v.lowStock}">

                                                <small class="text-warning-emphasis fw-semibold">
                                                    Sắp hết
                                                </small>

                                            </c:when>

                                        </c:choose>

                                    </div>

                                    <%-- HISTORY BUTTON --%>
                                    <a class="btn btn-outline-primary"
                                       href="${back}&amp;screen=history&amp;historyVariantId=${v.variantId}">

                                        Lịch sử

                                    </a>

                                    <%-- ADMIN ADJUSTMENT BUTTON --%>
                                    <c:if test="${canAdjustStock
                                                  and v.editable
                                                  and sessionScope.loggedInUser.admin}">

                                          <a class="btn btn-primary"
                                             href="${back}&amp;screen=adjust&amp;itemId=${v.variantId}">

                                              Điều chỉnh

                                          </a>

                                    </c:if>

                                </div>

                            </c:forEach>

                            <%-- SHOW MORE VARIANTS --%>
                            <button class="btn btn-light mt-2 more"
                                    type="button"
                                    hidden>

                                Xem thêm

                            </button>

                        </div>

                    </details>

                </c:forEach>

                <%-- PAGINATION --%>
                <div class="line justify-content-between p-3 border-top">

                    <span>

                        Tìm thấy

                        <strong>${totalItems}</strong>

                        sản phẩm

                    </span>

                    <nav class="line"
                         aria-label="Phân trang tồn kho">

                        <c:if test="${pageNumber gt 1}">

                            <a class="btn btn-sm btn-light border"
                               href="${baseUrl}&amp;page=${pageNumber - 1}">

                                <i class="bi bi-chevron-left"></i>
                                Trang trước

                            </a>

                        </c:if>

                        <span>
                            Trang ${pageNumber} / ${totalPages}
                        </span>

                        <c:if test="${pageNumber lt totalPages}">

                            <a class="btn btn-sm btn-light border"
                               href="${baseUrl}&amp;page=${pageNumber + 1}">

                                Trang sau
                                <i class="bi bi-chevron-right"></i>

                            </a>

                        </c:if>

                    </nav>

                </div>

            </div>

            <%-- DYNAMIC VARIANT FILTERING --%>
            <script>
                (() => {

                    const focus = new URLSearchParams(
                            window.location.search
                            ).get("focus");

                    const groups = document.querySelectorAll(
                            "#inv details"
                            );

                    for (const group of groups) {

                        const reset = group.querySelector(".reset");
                        const more = group.querySelector(".more");

                        const fields = new Map();

                        const options = new Map();

                        // Collect variant attributes.
                        const rows = Array.from(
                                group.querySelectorAll(".result"),
                                element => {

                                    const values = new Map();

                                    element.querySelectorAll("[data-attr]")
                                            .forEach(node => {

                                                const attr = node.dataset.attr;

                                                const value = node.dataset.val;

                                                values.set(attr, value);

                                                if (!options.has(attr)) {

                                                    options.set(
                                                            attr,
                                                            new Set()
                                                            );
                                                }

                                                options.get(attr).add(value);
                                            });

                                    return {
                                        element: element,
                                        values: values
                                    };
                                });

                        // Show four variants by default.
                        let limit = 4;

                        // Filter matching variants.
                        function render() {

                            let count = 0;

                            for (const row of rows) {

                                const matched = [...fields].every(
                                        ([key, select]) => {

                                    return !select.value
                                            || select.value
                                            === row.values.get(key);
                                });

                                if (matched) {

                                    count++;

                                    row.element.hidden = count > limit;

                                } else {

                                    row.element.hidden = true;
                                }
                            }

                            group.querySelector(".count").textContent
                                    = count
                                    + " / "
                                    + rows.length
                                    + " phiên bản";

                            more.hidden = count <= limit;
                        }

                        // Generate dropdowns dynamically.
                        for (const [key, values] of options) {

                            const label = document.createElement(
                                    "label"
                                    );
                            label.textContent = key;

                            const select = document.createElement(
                                    "select"
                                    );

                            select.className = "form-select mt-1";

                            select.add(
                                    new Option("Tất cả", "")
                                    );

                            const sortedValues = [...values].sort(
                                    (a, b) => a.localeCompare(
                                        b,
                                        "vi",
                                        {numeric: true}
                                )
                            );

                            for (const value of sortedValues) {

                                select.add(
                                        new Option(value, value)
                                        );
                            }

                            select.onchange = () => {

                                limit = 4;

                                render();
                            };

                            fields.set(key, select);

                            label.append(select);

                            reset.before(label);
                        }

                        // Hide reset when no attributes exist.
                        reset.hidden = !fields.size;

                        // Reset all filters.
                        reset.onclick = () => {

                            fields.forEach(select => {

                                select.value = "";
                            });

                            limit = 4;

                            render();
                        };

                        // Load more variants.
                        more.onclick = () => {

                            limit += 4;

                            render();
                        };

                        // Reopen previously adjusted variant.
                        const selected = rows.find(
                                row => row.element.dataset.id === focus
                        );

                        if (selected) {

                            group.open = true;

                            fields.forEach((select, key) => {

                                select.value
                                        = selected.values.get(key) || "";
                            });

                            limit = rows.length;
                        }

                        render(); 
                        
                    }
                })();
            </script>

        </c:otherwise>

    </c:choose>

</div>

<%@include file="/WEB-INF/include/footer.jsp"%>