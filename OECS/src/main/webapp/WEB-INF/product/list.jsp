<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">

<c:url var="productPath" value="/product"/>
<c:url var="productListUrl" value="/product">
    <c:param name="view" value="list"/>
    <c:if test="${not empty filterCategoryId}">
        <c:param name="categoryId" value="${filterCategoryId}"/>
    </c:if>
</c:url>
<c:if test="${not empty filterCategoryId or not empty categoryFilterError}">
    <div class="d-flex flex-wrap gap-3 mb-3">
        <a href="${productPath}?view=list" class="link-primary">Tất cả sản phẩm</a>
    </div>
</c:if>
<c:if test="${not empty categoryFilterError}">
    <div class="alert alert-warning" role="alert"><c:out value="${categoryFilterError}"/></div>
</c:if>
<c:if test="${empty categoryFilterError}">
<c:if test="${not empty sessionScope.successMsg}">
    <div class="alert alert-success" role="status"><c:out value="${sessionScope.successMsg}"/></div>
    <c:remove var="successMsg" scope="session"/>
</c:if>
<c:if test="${not empty sessionScope.errorMsg}">
    <div class="alert alert-danger" role="alert"><c:out value="${sessionScope.errorMsg}"/></div>
    <c:remove var="errorMsg" scope="session"/>
</c:if>
<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4 management-page-heading">
    <div>
        <c:choose>
            <c:when test="${not empty filterCategory}">
                <h3 class="fw-bold text-dark text-break mb-1">
                    Sản phẩm thuộc danh mục <c:out value="${filterCategory.categoryName}"/>
                </h3>
                <p class="text-muted fs-7 mb-0">Danh sách bao gồm sản phẩm của các danh mục con, nếu có.</p>
            </c:when>
            <c:otherwise>
                <h3 class="fw-bold text-dark mb-1">Quản lý sản phẩm</h3>
                <p class="text-muted fs-7 mb-0">Hiển thị và quản lý toàn bộ sản phẩm trong hệ thống.</p>
            </c:otherwise>
        </c:choose>
    </div>

    <c:if test="${sessionScope.loggedInUser.admin}"><a href="${pageContext.request.contextPath}/product?view=create" class="btn btn-primary btn-md fw-semibold px-3 py-2 shadow-sm rounded-3 management-create">
            <i class="bi bi-plus-lg me-1"></i> Thêm sản phẩm
        </a></c:if>
    </div>

<c:if test="${not listFailed}">
    <div class="row g-3 mb-4 management-summary">
        <div class="col-12 col-md-4">
            <div class="stat-card">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Tổng sản phẩm</span>
                    <span class="badge bg-primary-subtle text-primary rounded-pill">
                        <i class="bi bi-box-seam"></i>
                    </span>
                </div>
                <div class="mt-2">
                    <span class="fs-3 fw-bold text-dark">${not empty productList ? fn:length(productList) : 0}</span>
                    <span class="text-success fs-7 ms-2">trong danh sách</span>
                </div>
            </div>
        </div>

        <div class="col-12 col-md-4">
            <div class="stat-card">
                <div class="d-flex justify-content-between align-items-center">
                    <span class="text-muted fs-7 fw-medium">Danh mục</span>
                    <span class="badge bg-success-subtle text-success rounded-pill">
                        <i class="bi bi-grid"></i>
                    </span>
                </div>
                <div class="mt-2">
                    <span class="fs-3 fw-bold text-dark">${empty productList ? 0 : productList.stream().map(p -> p.categoryId).distinct().count()}</span>
                    <span class="text-muted fs-7 ms-2">trong danh sách</span>
                </div>
            </div>
        </div>


    </div>


</c:if>
<div class="card-custom overflow-hidden">

    <div class="p-3 border-bottom d-flex justify-content-between align-items-center">
        <form action="${productPath}" method="get" class="management-filters">
<input type="hidden" name="view" value="list"><c:if test="${not empty filterCategoryId}"><input type="hidden" name="categoryId" value="${filterCategoryId}"></c:if>
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" aria-label="Tìm sản phẩm" name="search" value="<c:out value='${param.search}' />" class="form-control" placeholder="Tìm tên sản phẩm, danh mục, hãng..."></span></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${fn:escapeXml(productListUrl)}"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
    </div>

    <div class="table-responsive">
        <table class="table table-custom align-middle">
            <thead>
                <tr>
                    <!--                    <th style="width: 50px;">#</th>-->
                    <th>HÌNH ẢNH</th>
                    <th>SẢN PHẨM</th>
                    <th>DANH MỤC</th>
                    <th>THƯƠNG HIỆU</th>
                    <th class="text-end">THAO TÁC</th>
                </tr>
            </thead>

            <tbody>
                <c:choose>
                    <c:when test="${listFailed}">
                        <tr>
                            <td colspan="5" class="text-center py-4">
                                <div class="alert alert-danger mb-0" role="alert">
                                    Không thể tải danh sách sản phẩm.
                                    <c:url var="retryProductList" value="/product">
                                        <c:param name="view" value="list"/>
                                        <c:if test="${not empty filterCategoryId}">
                                            <c:param name="categoryId" value="${filterCategoryId}"/>
                                        </c:if>
                                        <c:if test="${not empty param.search}">
                                            <c:param name="search" value="${param.search}"/>
                                        </c:if>
                                    </c:url>
                                    <a class="alert-link" href="${fn:escapeXml(retryProductList)}">Thử lại</a>
                                </div>
                            </td>
                        </tr>
                    </c:when>
                    <c:when test="${not empty productList}">
                        <c:forEach items="${productList}" var="product">
                            <tr>
                                <!--                                <td>
                                                                    <span class="badge bg-light text-secondary border">#${product.productId}</span>
                                                                </td>-->

                                <td>
                                    <c:choose>
                                        <c:when test="${not empty product.imageUrl}">
                                            <img src="${pageContext.request.contextPath}/${fn:escapeXml(product.imageUrl)}" class="img-thumbnail rounded" style="width: 50px; height: 50px; object-fit: cover;">
                                        </c:when>
                                        <c:otherwise>
                                            <div class="bg-light text-secondary d-flex align-items-center justify-content-center rounded border" style="width: 50px; height: 50px;">
                                                <i class="bi bi-image fs-5"></i>
                                            </div>
                                        </c:otherwise>
                                    </c:choose>
                                </td>

                                <td>
                                    <div class="fw-bold text-dark"><c:out value="${product.productName}" /></div>
                                    <c:choose>
                                        <c:when test="${product.archived}"><span class="badge bg-secondary">Đã xóa (lưu trữ)</span></c:when>
                                        <c:when test="${product.discontinued}"><span class="badge bg-warning text-dark">Ngừng kinh doanh</span></c:when>
                                        <c:otherwise><span class="badge bg-success">Đang kinh doanh</span></c:otherwise>
                                    </c:choose>
                                    <small class="text-muted">Ngày: <c:out value="${product.createdAt}" /></small>
                                </td>

                                <td>
                                    <c:choose>
                                        <c:when test="${product.category != null}">
                                            <span class="badge bg-primary-subtle text-primary border border-primary-subtle">
                                                <i class="bi bi-folder me-1"></i> <c:out value="${product.category.categoryName}" />
                                            </span>
                                        </c:when>
                                        <c:otherwise><span class="text-muted">Không có</span></c:otherwise>
                                    </c:choose>
                                </td>

                                <td>
                                    <c:choose>
                                        <c:when test="${product.brand != null}">
                                            <span class="badge bg-info-subtle text-info border border-info-subtle">
                                                <c:out value="${product.brand.brandName}" />
                                            </span>
                                        </c:when>
                                        <c:otherwise><span class="text-muted">Không có</span></c:otherwise>
                                    </c:choose>
                                </td>

                                <td class="text-end">
                                    <div class="d-inline-flex flex-wrap justify-content-end gap-1">
                                        <c:url var="productDetailUrl" value="/product">
                                            <c:param name="view" value="detail"/>
                                            <c:param name="id" value="${product.productId}"/>
                                            <c:if test="${not empty filterCategoryId}">
                                                <c:param name="categoryId" value="${filterCategoryId}"/>
                                            </c:if>
                                            <c:if test="${not empty param.search}">
                                                <c:param name="search" value="${param.search}"/>
                                            </c:if>
                                        </c:url>
                                        <a class="btn btn-sm btn-outline-primary management-action" href="${fn:escapeXml(productDetailUrl)}" title="Xem chi tiết" aria-label="Xem chi tiết"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Xem chi tiết</span></a>
                                        <c:if test="${sessionScope.loggedInUser.admin}"><a href="${pageContext.request.contextPath}/product?view=edit&amp;id=${product.productId}" class="btn btn-sm btn-light text-primary border rounded-2 management-action" title="Chỉnh sửa" aria-label="Chỉnh sửa"><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Chỉnh sửa</span></a></c:if>
                                        <c:if test="${sessionScope.loggedInUser.admin}">
                                            <c:choose>
                                                <c:when test="${product.archived}">
                                                    <a class="btn btn-sm btn-outline-primary management-action" href="${productPath}?view=restore&amp;id=${product.productId}" title="Khôi phục" aria-label="Khôi phục"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i><span class="visually-hidden">Khôi phục</span></a>
                                                </c:when>
                                                <c:otherwise>
                                                    <a class="btn btn-sm btn-outline-danger management-action management-action-danger" href="${productPath}?view=delete&amp;id=${product.productId}" title="Xóa" aria-label="Xóa"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">Xóa</span></a>
                                                </c:otherwise>
                                            </c:choose>
                                        </c:if>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                    </c:when>

                    <c:otherwise>
                        <tr>
                            <td colspan="5" class="text-center py-5">
                                <i class="bi bi-box-seam fs-1 text-secondary"></i>
                                <c:choose>
                                    <c:when test="${not empty fn:trim(param.search)}">
                                        <p class="fw-medium mt-2 mb-1">Không tìm thấy sản phẩm phù hợp.</p>
                                        <a href="${fn:escapeXml(productListUrl)}">Xóa bộ lọc tìm kiếm</a>
                                    </c:when>
                                    <c:when test="${not empty filterCategory}">
                                        <p class="fw-medium mt-2 mb-1">Danh mục này chưa có sản phẩm.</p>
                                    </c:when>
                                    <c:otherwise>
                                        <p class="fw-medium mt-2 mb-1">Chưa có sản phẩm nào.</p>
                                        <c:if test="${sessionScope.loggedInUser.admin}">
                                            <small class="text-muted">Nhấn “Thêm sản phẩm” để bắt đầu.</small>
                                        </c:if>
                                    </c:otherwise>
                                </c:choose>
                            </td>
                        </tr>
                    </c:otherwise>
                </c:choose>
            </tbody>
        </table>
    </div>

    <c:if test="${not listFailed}">
        <div class="p-3 border-top bg-white">
            <span class="text-muted fs-7">
                Hiển thị <strong>${not empty productList ? fn:length(productList) : 0}</strong> sản phẩm
            </span>
        </div>
    </c:if>

</div>

</c:if>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
