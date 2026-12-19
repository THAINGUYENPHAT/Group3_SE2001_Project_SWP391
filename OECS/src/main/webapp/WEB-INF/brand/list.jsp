<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>
<%@taglib prefix="fn" uri="jakarta.tags.functions" %>

<%@include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen">

<div class="brand-management">
<div class="brand-page-heading management-page-heading">
    <div>
        <h1>Quản lý thương hiệu</h1>
        <p>Danh sách thương hiệu và các sản phẩm liên kết trong hệ thống.</p>
    </div>
    <c:if test="${sessionScope.loggedInUser.admin}">
        <a class="btn btn-primary brand-create" href="${pageContext.request.contextPath}/brand?view=create">
            <i class="bi bi-plus-lg" aria-hidden="true"></i>Thêm thương hiệu
        </a>
    </c:if>
</div>

<c:if test="${not empty param.success}">
    <div class="alert alert-success alert-dismissible fade show" role="alert">
        <c:choose>
            <c:when test="${param.success == 'create'}">
                Thêm thương hiệu thành công.
            </c:when>
            <c:when test="${param.success == 'edit'}">
                Cập nhật thương hiệu thành công.
            </c:when>
            <c:when test="${param.success == 'delete'}">
                Đã ngừng hoạt động thương hiệu.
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
                Không thể xóa thương hiệu vì vẫn còn sản phẩm liên kết.
                Hãy chuyển các sản phẩm sang thương hiệu khác trước.
            </c:when>
            <c:when test="${param.error == 'changed'}">
                Thương hiệu đã thay đổi hoặc đã ngừng hoạt động. Vui lòng kiểm tra lại danh sách.
            </c:when>
            <c:when test="${param.error == 'notFound'}">
                Không tìm thấy thương hiệu.
            </c:when>
            <c:when test="${param.error == 'invalidId'}">
                ID thương hiệu không hợp lệ.
            </c:when>
            <c:when test="${param.error == 'delete'}">
                Không thể xóa thương hiệu.
            </c:when>
            <c:otherwise>
                Đã xảy ra lỗi khi xử lý thương hiệu. Vui lòng thử lại.
            </c:otherwise>
        </c:choose>
        <button type="button" class="btn-close"
                data-bs-dismiss="alert" aria-label="Đóng"></button>
    </div>
</c:if>


<%-- UC-17.1 EX01: Retry the same search without treating a failed query as an empty list. --%>
<c:choose>
    <c:when test="${requestScope.loadError}">
        <c:url var="retryUrl" value="/brand">
            <c:param name="view" value="list"/>
            <c:param name="keyword" value="${keyword}"/>
            <c:param name="page" value="${currentPage}"/>
            <c:if test="${savedId > 0}">
                <c:param name="id" value="${savedId}"/>
            </c:if>
        </c:url>

        <div class="card border-0 shadow-sm rounded-4 text-center" role="alert">
            <div class="card-body py-5">
                <i class="bi bi-exclamation-circle text-danger fs-1" aria-hidden="true"></i>
                <h4 class="h5 fw-semibold mt-3">Không thể tải danh sách thương hiệu</h4>
                <p class="text-muted mb-4">Đã xảy ra lỗi khi tải dữ liệu. Vui lòng thử lại.</p>
                <a href="<c:out value='${retryUrl}'/>" class="btn btn-primary px-4">
                    <i class="bi bi-arrow-clockwise me-1" aria-hidden="true"></i>
                    Thử lại
                </a>
            </div>
        </div>
    </c:when>
    <c:otherwise>
<div class="brand-summary" aria-label="Tổng quan thương hiệu">
    <div class="stat-card">
        <div class="d-flex align-items-center justify-content-between">
            <span class="text-muted">${empty keyword ? 'Tổng thương hiệu' : 'Kết quả tìm kiếm'}</span>
            <span class="badge bg-primary-subtle text-primary rounded-pill"><i class="bi bi-tags" aria-hidden="true"></i></span>
        </div>
        <div class="brand-stat-value"><strong>${totalBrands}</strong><span>Thương hiệu</span></div>
    </div>
    <div class="stat-card">
        <div class="d-flex align-items-center justify-content-between">
            <span class="text-muted">Đang kinh doanh</span>
            <span class="badge bg-success-subtle text-success rounded-pill"><i class="bi bi-check-circle" aria-hidden="true"></i></span>
        </div>
        <div class="brand-stat-value"><strong>${tradingBrandCount}</strong><span>Thương hiệu có sản phẩm</span></div>
    </div>
</div>

<div class="card-custom brand-list-card">
    <form action="${pageContext.request.contextPath}/brand" method="get" class="management-filters">
<input type="hidden" name="view" value="list">
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input id="brand-keyword" type="search" name="keyword" class="form-control" placeholder="Nhập tên thương hiệu..." value="<c:out value='${keyword}'/>"></span></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/brand?view=list"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>

        <div class="table-responsive">
            <table class="table table-custom align-middle mb-0">
                <thead>
                    <tr>
                        <th style="width: 100px;">Mã</th>
                        <th>THƯƠNG HIỆU</th>
                        <th>TRẠNG THÁI</th>
                        <c:if test="${sessionScope.loggedInUser.admin}"><th style="width: 140px;" class="text-end">Thao tác</th></c:if>
                    </tr>
                </thead>
                <tbody>
                <c:choose>
                    <c:when test="${not empty brandList}">
                        <c:forEach items="${brandList}" var="brand">
                            <c:set var="brandSlug" value="${fn:toLowerCase(fn:replace(brand.brandName, ' ', ''))}" />
                            <tr id="brand-${brand.brandId}"
                                class="${savedId eq brand.brandId ? 'table-primary' : ''}"
                                style="scroll-margin-top: 7rem">
                                <td>
                                    <span class="badge bg-light text-secondary border fw-semibold">#${brand.brandId}</span>
                                </td>
                                <td>
                                    <div class="d-flex align-items-center gap-3">
                                        <div class="brand-logo-box">
                                            <c:choose>
                                                <c:when test="${not empty brand.logoUrl}">
                                                    <img src="<c:out value='${brand.logoUrl}'/>"
                                                         alt="<c:out value='${brand.brandName}'/>"
                                                         class="brand-logo-img"
                                                         onerror="this.onerror=null; this.src='https://cdn.simpleicons.org/${brandSlug}'; this.onerror=function(){ this.style.display='none'; this.nextElementSibling.style.display='flex'; };">
                                                    <div class="avatar-initial" style="display: none;">
                                                        ${brand.brandName.substring(0, 1).toUpperCase()}
                                                    </div>
                                                </c:when>
                                                <c:otherwise>
                                                    <img src="https://cdn.simpleicons.org/${brandSlug}"
                                                         alt="<c:out value='${brand.brandName}'/>"
                                                         class="brand-logo-img"
                                                         onerror="this.style.display='none'; this.nextElementSibling.style.display='flex';">
                                                    <div class="avatar-initial" style="display: none;">
                                                        ${brand.brandName.substring(0, 1).toUpperCase()}
                                                    </div>
                                                </c:otherwise>
                                            </c:choose>
                                        </div>

                                        <div>
                                            <div class="fw-bold text-dark fs-6"><c:out value="${brand.brandName}"/></div>
                                            <div class="text-muted small">${empty productCounts[brand.brandId] ? 0 : productCounts[brand.brandId]} sản phẩm liên kết</div>
                                        </div>
                                    </div>
                                </td>
                                <td>
                                    <%-- UC-17.1: The badge reflects product links. FR-14 keeps inactive records. --%>
                                    <c:choose>
                                        <c:when test="${productCounts[brand.brandId] gt 0}">
                                            <span class="badge bg-success-subtle text-success border border-success-subtle rounded-pill px-3 py-1">
                                                <i class="bi bi-check-circle-fill me-1"></i>
                                                Đang kinh doanh
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge bg-secondary-subtle text-secondary border border-secondary-subtle rounded-pill px-3 py-1">
                                                <i class="bi bi-box me-1"></i>
                                                Chưa có sản phẩm
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                    <c:if test="${not brand.active}">
                                        <div class="small text-muted mt-1">Đã ngừng hoạt động</div>
                                    </c:if>
                                </td>
                                <c:if test="${sessionScope.loggedInUser.admin}">
                                    <td class="text-end">
                                        <div class="brand-actions">
                                            <a href="${pageContext.request.contextPath}/brand?view=edit&amp;id=${brand.brandId}" class="brand-action" title="Chỉnh sửa thương hiệu" aria-label="Chỉnh sửa thương hiệu <c:out value='${brand.brandName}'/>"><i class="bi bi-pencil-square" aria-hidden="true"></i></a>
                                            <c:if test="${brand.active}">
                                            <a href="${pageContext.request.contextPath}/brand?view=delete&amp;id=${brand.brandId}" class="brand-action brand-action-danger" title="Xóa thương hiệu" aria-label="Xóa thương hiệu <c:out value='${brand.brandName}'/>"><i class="bi bi-trash" aria-hidden="true"></i></a>
                                            </c:if>
                                        </div>
                                    </td>
                                </c:if>
                            </tr>
                        </c:forEach>
                    </c:when>
                    <c:otherwise>
                        <tr>
                            <td colspan="${sessionScope.loggedInUser.admin ? 4 : 3}" class="text-center py-5">
                                <div class="text-muted py-3">
                                    <i class="bi bi-inbox fs-1 d-block mb-2 text-secondary"></i>
                                    <p class="mb-0 fw-medium">${empty keyword ? 'Chưa có thương hiệu nào' : 'Không tìm thấy thương hiệu phù hợp'}</p>
                                    <small class="text-muted">${not empty keyword ? 'Thử tìm kiếm bằng tên thương hiệu khác.' : sessionScope.loggedInUser.admin ? 'Chọn Thêm thương hiệu để tạo mới.' : 'Chưa có dữ liệu thương hiệu.'}</small>
                                </div>
                            </td>
                        </tr>
                    </c:otherwise>
                </c:choose>
            </tbody>
        </table>
    </div>


    <div class="p-3 border-top d-flex flex-column flex-sm-row justify-content-between align-items-center gap-3 bg-white">

        <span class="text-muted fs-7">
            Hiển thị
            <strong>${startItem}</strong> - <strong>${endItem}</strong>
            trên tổng số <strong>${totalBrands}</strong> thương hiệu
        </span>

        <c:if test="${totalPages > 1}">
            <c:url var="prevUrl" value="/brand">
                <c:param name="view" value="list"/>
                <c:param name="page" value="${currentPage - 1}"/>
                <c:if test="${not empty keyword}">
                    <c:param name="keyword" value="${keyword}"/>
                </c:if>
            </c:url>

            <c:url var="nextUrl" value="/brand">
                <c:param name="view" value="list"/>
                <c:param name="page" value="${currentPage + 1}"/>
                <c:if test="${not empty keyword}">
                    <c:param name="keyword" value="${keyword}"/>
                </c:if>
            </c:url>

            <ul class="pagination pagination-sm mb-0">

                <li class="page-item ${currentPage == 1 ? 'disabled' : ''}">
                    <a class="page-link"
                       href="${currentPage > 1 ? prevUrl : '#'}">
                        Trước
                    </a>
                </li>

                <c:forEach begin="1" end="${totalPages}" var="p">
                    <c:url var="pageUrl" value="/brand">
                        <c:param name="view" value="list"/>
                        <c:param name="page" value="${p}"/>
                        <c:if test="${not empty keyword}">
                            <c:param name="keyword" value="${keyword}"/>
                        </c:if>
                    </c:url>

                    <li class="page-item ${p == currentPage ? 'active' : ''}">
                        <a class="page-link" href="${pageUrl}">
                            ${p}
                        </a>
                    </li>
                </c:forEach>

                <li class="page-item ${currentPage == totalPages ? 'disabled' : ''}">
                    <a class="page-link"
                       href="${currentPage < totalPages ? nextUrl : '#'}">
                        Sau
                    </a>
                </li>

            </ul>
        </c:if>

    </div>

</div>

    </c:otherwise>
</c:choose>

</div>


</div>
<%@include file="/WEB-INF/include/footer.jsp" %>
