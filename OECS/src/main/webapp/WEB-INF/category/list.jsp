<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>
<%@taglib prefix="fn" uri="jakarta.tags.functions" %>

<%@include file="/WEB-INF/include/header.jsp" %>

<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý danh mục</h3>
        <p class="text-muted fs-7 mb-0">
            Quản lý danh mục gốc và danh mục con của các sản phẩm trong hệ thống.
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

            <tbody>
                <c:choose>
                    <c:when test="${not empty categoryList}">
                        <c:forEach items="${categoryList}" var="category">
                            <tr>
                                <td>
                                    <span class="badge bg-light text-secondary border fw-semibold">
                                        #${category.categoryId}
                                    </span>
                                </td>

                                <td>
                                    <div class="d-flex align-items-center gap-2"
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
                                        <div class="fw-semibold text-dark">
                                            <c:if test="${not empty category.parentId}">
                                                <i class="bi bi-arrow-return-right text-muted me-1" aria-hidden="true"></i>
                                            </c:if>
                                            <c:out value="${category.categoryName}"/>
                                        </div>
                                    </div>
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
                                    <span class="fw-semibold text-dark">${productCounts[category.categoryId]}</span>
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