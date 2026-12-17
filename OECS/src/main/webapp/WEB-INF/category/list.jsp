<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>
<%@taglib prefix="fn" uri="jakarta.tags.functions" %>

<%@include file="/WEB-INF/include/header.jsp" %>

<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý danh mục</h3>
        <p class="text-muted fs-7 mb-0">
            Nhấn tên danh mục hoặc số sản phẩm để mở danh sách ngay bên dưới.
        </p>
    </div>
    <a class="btn btn-primary fw-semibold px-3 py-2 rounded-3"
       href="${pageContext.request.contextPath}/category?view=create">
        <i class="bi bi-plus-lg me-1" aria-hidden="true"></i> Thêm danh mục
    </a>
</div>
<%-- Thống kê danh mục --%>
<c:set var="usedCategoryCount" value="${0}" />

<c:forEach items="${categoryList}" var="statCategory">
    <c:if test="${productCounts[statCategory.categoryId] > 0
                  or childCounts[statCategory.categoryId] > 0}">
        <c:set var="usedCategoryCount" value="${usedCategoryCount + 1}" />
    </c:if>
</c:forEach>

<div class="row g-3 mb-4">
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tổng danh mục</span>
                <span class="badge bg-primary-subtle text-primary rounded-pill">
                    <i class="bi bi-layers"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${not empty categoryList ? fn:length(categoryList) : 0}</span>
                <span class="text-muted fs-7 ms-2">trong danh sách</span>
            </div>
        </div>
    </div>

    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đang sử dụng</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-check-circle"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${usedCategoryCount}</span>
                <span class="text-success fs-7 ms-2">danh mục</span>
            </div>
        </div>
    </div>

    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Quản lý</span>
                <span class="badge bg-info-subtle text-info rounded-pill">
                    <i class="bi bi-shield-lock"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${sessionScope.loggedInUser.admin ? 'Admin' : 'Staff'}</span>
                <span class="text-muted fs-7 ms-2">${sessionScope.loggedInUser.admin ? 'Quản lý danh mục' : 'Chỉ xem thông tin'}</span>
            </div>
        </div>
    </div>
</div>
<c:if test="${not empty param.success}">
    <div class="alert alert-success alert-dismissible fade show" role="alert">
        <c:choose>
            <c:when test="${param.success == 'create'}">
                Thêm danh mục thành công.
            </c:when>
            <c:when test="${param.success == 'edit'}">
                Cập nhật danh mục thành công.
            </c:when>
            <c:when test="${param.success == 'delete'}">
                Xóa danh mục thành công.
            </c:when>
        </c:choose>
        <button type="button" class="btn-close"
                data-bs-dismiss="alert" aria-label="Đóng"></button>
    </div>
</c:if>

<c:if test="${not empty param.error}">
    <div class="alert alert-danger alert-dismissible fade show" role="alert">
        <c:choose>
            <c:when test="${param.error == 'hasProducts'}">
                Không thể xóa danh mục vì vẫn còn sản phẩm hoặc danh mục con.
                Hãy xử lý các dữ liệu liên quan trước.
            </c:when>
            <c:when test="${param.error == 'notFound'}">
                Danh mục không tồn tại hoặc đã bị xóa.
            </c:when>
            <c:when test="${param.error == 'invalidId'}">
                ID danh mục không hợp lệ.
            </c:when>
            <c:when test="${param.error == 'name'}">
                Vui lòng nhập tên danh mục hợp lệ.
            </c:when>
            <c:when test="${param.error == 'parent'}">
                Danh mục cha không hợp lệ.
            </c:when>
            <c:when test="${param.error == 'delete'}">
                Không thể xóa danh mục.
            </c:when>
            <c:otherwise>
                Đã xảy ra lỗi khi xử lý danh mục. Vui lòng thử lại.
            </c:otherwise>
        </c:choose>
        <button type="button" class="btn-close"
                data-bs-dismiss="alert" aria-label="Đóng"></button>
    </div>
</c:if>

<c:choose>
    <c:when test="${categoryProductsFailed}">
        <div class="alert alert-warning" role="alert">Chưa tải được sản phẩm. Bạn có thể tìm kiếm lại để thử lại.</div>
    </c:when>
    <c:when test="${requestScope.productsByCategory eq null}">
        <div class="alert alert-warning" role="alert">CategoryServlet chưa được cập nhật. Hãy build và triển khai lại ứng dụng.</div>
    </c:when>
    <c:when test="${not empty categoryProductsError}">
        <div class="alert alert-warning" role="alert" data-category-error><c:out value="${categoryProductsError}"/></div>
    </c:when>
</c:choose>
<c:set var="productsReady" value="${requestScope.productsByCategory ne null}"/>

<div class="card-custom overflow-hidden">

    <div class="p-3 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-3">
        <form action="${pageContext.request.contextPath}/category" method="get"
              class="d-flex align-items-center gap-2 flex-grow-1 mb-0"
              style="flex-basis: 300px; max-width: 540px; min-width: 0;">
            <input type="hidden" name="view" value="list">
            <div class="position-relative flex-grow-1" style="min-width: 0;">
                <i class="bi bi-search position-absolute top-50 start-0 translate-middle-y ms-3 text-muted" aria-hidden="true"></i>
                <input type="search" name="keyword" class="form-control ps-5"
                       placeholder="Tìm kiếm danh mục..." aria-label="Tìm kiếm danh mục"
                       value="<c:out value='${keyword}'/>">
            </div>
            <button type="submit" class="btn btn-primary text-nowrap">Tìm kiếm</button>
            <c:if test="${not empty keyword}">
                <a href="${pageContext.request.contextPath}/category?view=list"
                   class="btn btn-light border" title="Xóa tìm kiếm" aria-label="Xóa tìm kiếm">
                    <i class="bi bi-x-lg" aria-hidden="true"></i>
                </a>
            </c:if>
        </form>

        <div class="d-flex flex-wrap align-items-center gap-2">
            <a class="btn btn-light border text-primary text-nowrap"
               href="${pageContext.request.contextPath}/category?view=variantAttributes"
               title="Cấu hình thuộc tính biến thể SKU theo danh mục">
                <i class="bi bi-layers me-1" aria-hidden="true"></i> Biến thể SKU
            </a>
            <a class="btn btn-light border text-primary text-nowrap"
               href="${pageContext.request.contextPath}/category?view=specificationAttributes"
               title="Cấu hình thông số kỹ thuật của sản phẩm theo danh mục">
                <i class="bi bi-clipboard-data me-1" aria-hidden="true"></i> Thông số kỹ thuật
            </a>
        </div>
    </div>

    <div class="table-responsive">
        <table class="table table-custom align-middle mb-0">
            <thead>
                <tr>
                    <th scope="col" class="text-nowrap">MÃ ID</th>
                    <th scope="col" style="min-width: 220px;">TÊN DANH MỤC</th>
                    <th scope="col" style="min-width: 150px;">DANH MỤC CHA</th>
                    <th scope="col" class="text-end text-nowrap">SẢN PHẨM</th>
                    <th scope="col" class="text-end text-nowrap">DANH MỤC CON</th>
                    <th scope="col" class="text-nowrap">TRẠNG THÁI</th>
                    <th scope="col" class="text-end text-nowrap">THAO TÁC</th>
                </tr>
            </thead>

            <tbody data-category-list>
                <c:choose>
                    <c:when test="${not empty categoryList}">
                        <c:forEach items="${categoryList}" var="category">
                            <c:set var="categoryOpen" value="${productsReady and expandedCategoryId eq category.categoryId}"/>
                            <c:set var="categoryProducts" value="${productsByCategory[category.categoryId]}"/>
                            <tr id="category-${category.categoryId}" data-category-id="${category.categoryId}" style="scroll-margin-top: 6rem;"
                                class="${categoryOpen ? 'table-primary' : ''}">
                                <td>
                                    <span class="badge bg-light text-secondary border fw-semibold">
                                        #${category.categoryId}
                                    </span>
                                </td>

                                <td>
                                    <button type="button" data-category-toggle class="d-inline-flex align-items-center gap-2 text-dark text-start border-0 bg-transparent rounded-2 py-1"
                                       aria-controls="products-${category.categoryId}" ${productsReady ? '' : 'disabled'}
                                       aria-expanded="${categoryOpen}"
                                       title="${categoryOpen ? 'Thu gọn danh sách' : 'Xem sản phẩm'}"
                                       style="padding-left: ${categoryDepths[category.categoryId] * 24}px;">
                                        <span class="d-inline-flex align-items-center justify-content-center rounded-2 flex-shrink-0 ${empty category.parentId ? 'bg-primary-subtle text-primary' : 'bg-light text-secondary border'}"
                                              style="width: 32px; height: 32px;">
                                            <c:choose>
                                                <c:when test="${empty category.parentId}">
                                                    <i class="bi bi-folder-fill" aria-hidden="true"></i>
                                                </c:when>
                                                <c:otherwise>
                                                    <i class="bi bi-folder2-open" aria-hidden="true"></i>
                                                </c:otherwise>
                                            </c:choose>
                                        </span>
                                        <span class="fw-semibold">
                                            <c:if test="${not empty category.parentId}">
                                                <i class="bi bi-arrow-return-right text-muted me-1" aria-hidden="true"></i>
                                            </c:if>
                                            <c:out value="${category.categoryName}"/>
                                        </span>
                                        <i aria-hidden="true" class="bi ${categoryOpen ? 'bi-chevron-up text-primary' : 'bi-chevron-down text-muted'} small"></i>
                                    </button>
                                </td>

                                <td>
                                    <c:choose>
                                        <c:when test="${empty category.parentId}">
                                            <span class="badge bg-primary-subtle text-primary border border-primary-subtle rounded-pill">
                                                <i class="bi bi-diagram-3 me-1"></i>
                                                Danh mục gốc
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="text-dark">
                                                <i class="bi bi-arrow-return-right text-muted me-1"></i>
                                                <c:choose>
                                                    <c:when test="${not empty categoryNames[category.parentId]}">
                                                        <c:out value="${categoryNames[category.parentId]}"/>
                                                    </c:when>
                                                    <c:otherwise>
                                                        ID #${category.parentId}
                                                    </c:otherwise>
                                                </c:choose>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>

                                <td class="text-end">
                                    <button type="button" data-category-toggle class="btn btn-sm btn-light border rounded-2 fw-semibold text-dark text-decoration-none"
                                       style="min-width: 2.25rem;" aria-controls="products-${category.categoryId}" ${productsReady ? '' : 'disabled'}
                                       aria-expanded="${categoryOpen}" title="${categoryOpen ? 'Thu gọn' : 'Xem sản phẩm'}">
                                        ${productCounts[category.categoryId]}<span class="visually-hidden"> sản phẩm thuộc <c:out value="${category.categoryName}"/></span>
                                    </button>
                                </td>

                                <td class="text-end">
                                    <span class="fw-semibold text-dark">${childCounts[category.categoryId]}</span>
                                </td>

                                <td>
                                    <c:choose>
                                        <c:when test="${productCounts[category.categoryId] > 0
                                                        or childCounts[category.categoryId] > 0}">
                                                <span class="badge bg-success-subtle text-success border border-success-subtle rounded-pill">
                                                    <i class="bi bi-check-circle-fill me-1"></i>
                                                    Đang sử dụng
                                                </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge bg-secondary-subtle text-secondary border border-secondary-subtle rounded-pill">
                                                <i class="bi bi-folder2-open me-1"></i>
                                                Chưa sử dụng
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>

                                <td class="text-end text-nowrap">
                                    <div class="d-inline-flex gap-1">
                                        <a href="${pageContext.request.contextPath}/category?view=edit&id=${category.categoryId}"
                                           class="btn btn-sm btn-light text-primary border rounded-2 px-2 py-1"
                                           title="Chỉnh sửa" aria-label="Chỉnh sửa danh mục">
                                            <i class="bi bi-pencil-square"></i>
                                        </a>

                                        <c:if test="${sessionScope.loggedInUser.admin}">

                                            <a href="${pageContext.request.contextPath}/category?view=delete&id=${category.categoryId}"
                                               class="btn btn-sm btn-light text-danger border rounded-2 px-2 py-1"
                                               title="Xóa" aria-label="Xóa danh mục">

                                                <i class="bi bi-trash"></i>

                                            </a>

                                        </c:if>
                                    </div>
                                </td>
                            </tr>
                            <c:if test="${productsReady}">
                                <tr id="products-${category.categoryId}" data-category-panel="${category.categoryId}"
                                    ${categoryOpen ? '' : 'hidden'}>
                                    <td colspan="7" class="bg-light p-3">
                                        <section class="card-custom bg-white border rounded-3 overflow-hidden"
                                                 aria-labelledby="category-products-title-${category.categoryId}">
                                            <div class="d-flex align-items-center justify-content-between gap-3 px-3 py-3 border-bottom">
                                                <div class="d-flex align-items-center gap-2 flex-wrap">
                                                    <i class="bi bi-box-seam text-primary" aria-hidden="true"></i>
                                                    <h4 id="category-products-title-${category.categoryId}" class="h6 fw-bold text-dark mb-0">
                                                        <c:out value="${category.categoryName}"/>
                                                    </h4>
                                                    <span class="badge bg-primary-subtle text-primary rounded-pill">
                                                        ${productCounts[category.categoryId]} sản phẩm
                                                    </span>
                                                    <c:if test="${childCounts[category.categoryId] gt 0}">
                                                        <small class="text-muted">Bao gồm các danh mục con</small>
                                                    </c:if>
                                                </div>
                                                <button type="button" data-category-close class="btn btn-sm btn-light border text-nowrap rounded-2" aria-controls="products-${category.categoryId}">
                                                    <i class="bi bi-chevron-up me-1" aria-hidden="true"></i>Thu gọn
                                                </button>
                                            </div>
                                            <c:choose>
                                                <c:when test="${empty categoryProducts}">
                                                    <p class="text-center text-muted py-4 mb-0">
                                                        <i class="bi bi-inbox me-2" aria-hidden="true"></i>Danh mục này chưa có sản phẩm.
                                                    </p>
                                                </c:when>
                                                <c:otherwise>
                                                    <ul class="list-group list-group-flush">
                                                        <c:forEach items="${categoryProducts}" var="item">
                                                            <li class="list-group-item px-3 py-3">
                                                                <div class="row align-items-center g-2">
                                                                    <div class="col-12 col-md-5">
                                                                        <div class="d-flex align-items-center gap-3">
                                                                            <c:choose>
                                                                                <c:when test="${not empty item.imageUrl}">
                                                                                    <c:choose>
                                                                                        <c:when test="${fn:startsWith(item.imageUrl, 'https://') or fn:startsWith(item.imageUrl, 'http://')}">
                                                                                            <c:set var="itemImage" value="${item.imageUrl}"/>
                                                                                        </c:when>
                                                                                        <c:otherwise>
                                                                                            <c:set var="itemImage" value="${pageContext.request.contextPath}${fn:startsWith(item.imageUrl, '/') ? '' : '/'}${item.imageUrl}"/>
                                                                                        </c:otherwise>
                                                                                    </c:choose>
                                                                                    <img src="${fn:escapeXml(itemImage)}" class="border rounded-2 flex-shrink-0 bg-white"
                                                                                         width="44" height="44" style="object-fit: contain;" alt="" loading="lazy">
                                                                                </c:when>
                                                                                <c:otherwise>
                                                                                    <span class="border rounded-2 bg-light d-inline-flex align-items-center justify-content-center text-secondary flex-shrink-0"
                                                                                          style="width:44px;height:44px;"><i class="bi bi-image" aria-hidden="true"></i></span>
                                                                                </c:otherwise>
                                                                            </c:choose>
                                                                            <div class="text-wrap text-break">
                                                                                <div class="fw-semibold text-dark"><c:out value="${item.productName}"/></div>
                                                                                <small class="text-muted">
                                                                                    #${item.productId} · <c:out value="${item.brand.brandName}"/>
                                                                                    <c:if test="${not empty item.modelCode}"> · <c:out value="${item.modelCode}"/></c:if>
                                                                                </small>
                                                                            </div>
                                                                        </div>
                                                                    </div>
                                                                    <div class="col-5 col-md-3">
                                                                        <span class="badge bg-primary-subtle text-primary border border-primary-subtle text-wrap">
                                                                            <i class="bi bi-folder me-1" aria-hidden="true"></i><c:out value="${categoryNames[item.categoryId]}"/>
                                                                        </span>
                                                                    </div>
                                                                    <div class="col-4 col-md-2">
                                                                        <c:choose>
                                                                            <c:when test="${item.archived}">
                                                                                <span class="badge bg-secondary-subtle text-secondary border rounded-pill">Đã lưu trữ</span>
                                                                            </c:when>
                                                                            <c:when test="${item.discontinued}">
                                                                                <span class="badge bg-warning-subtle text-dark border border-warning-subtle rounded-pill">Ngừng kinh doanh</span>
                                                                            </c:when>
                                                                            <c:otherwise>
                                                                                <span class="badge bg-success-subtle text-success border border-success-subtle rounded-pill">Đang kinh doanh</span>
                                                                            </c:otherwise>
                                                                        </c:choose>
                                                                    </div>
                                                                    <div class="col-3 col-md-2 text-end">
                                                                        <a class="btn btn-sm btn-light text-primary border rounded-2 text-nowrap"
                                                                           href="${pageContext.request.contextPath}/product?view=detail&amp;id=${item.productId}"
                                                                           target="_blank" rel="noopener" title="Mở chi tiết trong thẻ mới">
                                                                            <i class="bi bi-box-arrow-up-right me-1" aria-hidden="true"></i>Chi tiết<span class="visually-hidden"> <c:out value="${item.productName}"/> (thẻ mới)</span>
                                                                        </a>
                                                                    </div>
                                                                </div>
                                                            </li>
                                                        </c:forEach>
                                                    </ul>
                                                </c:otherwise>
                                            </c:choose>
                                        </section>
                                    </td>
                                </tr>
                            </c:if>
                        </c:forEach>
                    </c:when>

                    <c:otherwise>
                        <tr>
                            <td colspan="7" class="text-center py-5">
                                <div class="text-muted py-3">
                                    <i class="bi bi-inbox fs-1 d-block mb-2 text-secondary"></i>
                                    <p class="mb-0 fw-medium">
                                        <c:choose>
                                            <c:when test="${not empty keyword}">
                                                Không tìm thấy danh mục phù hợp.
                                            </c:when>
                                            <c:otherwise>
                                                Chưa có danh mục nào.
                                            </c:otherwise>
                                        </c:choose>
                                    </p>
                                    <small class="text-muted">
                                        <c:choose>
                                            <c:when test="${not empty keyword}">
                                                Thử tìm kiếm bằng từ khóa khác.
                                            </c:when>
                                            <c:otherwise>
                                                Nhấn "Thêm danh mục" để bắt đầu tạo dữ liệu.
                                            </c:otherwise>
                                        </c:choose>
                                    </small>
                                </div>
                            </td>
                        </tr>
                    </c:otherwise>
                </c:choose>
            </tbody>
        </table>
    </div>

    <div class="p-3 border-top bg-white">
        <span class="text-muted fs-7">
            Tổng cộng <strong>${totalCategories}</strong> danh mục
            <c:if test="${not empty keyword}">
                phù hợp với từ khóa
                "<strong><c:out value='${keyword}'/></strong>"
            </c:if>
        </span>
    </div>
</div>

<%@include file="/WEB-INF/include/footer.jsp" %>
