<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>

<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:choose>
    <c:when test="${productAction eq 'delete'}">
        <c:set var="heading" value="Xóa sản phẩm"/>
        <c:set var="reason" value="Sản phẩm sẽ bị ẩn khỏi cửa hàng. Admin có thể khôi phục sau khi xóa."/>
        <c:set var="submitLabel" value="Xác nhận xóa"/>
        <c:set var="tone" value="danger"/>
        <c:set var="icon" value="bi-trash"/>
    </c:when>
    <c:when test="${productAction eq 'restore'}">
        <c:set var="heading" value="Khôi phục sản phẩm"/>
        <c:set var="reason" value="Sản phẩm sẽ trở về trạng thái ngừng kinh doanh. Khách có thể xem nhưng chưa thể mua."/>
        <c:set var="submitLabel" value="Xác nhận khôi phục"/>
        <c:set var="tone" value="primary"/>
        <c:set var="icon" value="bi-arrow-counterclockwise"/>
    </c:when>
    <c:when test="${productAction eq 'reactivate'}">
        <c:set var="heading" value="Kinh doanh trở lại"/>
        <c:set var="reason" value="Các phiên bản đang hoạt động và còn hàng khả dụng có thể được mua lại khi danh mục và thương hiệu đang hoạt động."/>
        <c:set var="submitLabel" value="Xác nhận bán lại"/>
        <c:set var="tone" value="success"/>
        <c:set var="icon" value="bi-play-circle"/>
    </c:when>
    <c:when test="${productAction eq 'discontinue'}">
        <c:set var="heading" value="Ngừng kinh doanh"/>
        <c:set var="reason" value="Sản phẩm vẫn hiển thị trên cửa hàng. Khách không thể thêm vào giỏ hoặc đặt mua mới."/>
        <c:set var="submitLabel" value="Xác nhận ngừng kinh doanh"/>
        <c:set var="tone" value="secondary"/>
        <c:set var="icon" value="bi-pause-circle"/>
    </c:when>
</c:choose>

<div class="row justify-content-center">
    <div class="col-md-8 col-lg-6">

        <div class="mb-3">
            <a href="${pageContext.request.contextPath}/product?view=list" class="text-decoration-none text-muted fw-medium">
                <i class="bi bi-arrow-left me-1"></i> Quay lại danh sách
            </a>
        </div>

        <div class="card shadow-sm border-0 rounded-4">
            <div class="card-body p-4 p-md-5 text-center">

                <div class="bg-${tone} bg-opacity-10 text-${tone} rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4" style="width: 72px; height: 72px;">
                    <i class="bi ${icon} fs-2"></i>
                </div>

                <h4 class="fw-bold text-dark mb-2"><c:out value="${heading}"/></h4>
                <p class="text-muted mb-2"><c:out value="${reason}"/></p>
                <p class="text-muted small mb-4">Dữ liệu sản phẩm, SKU và lịch sử đơn hàng được giữ nguyên.</p>

                <div class="bg-light rounded-3 p-3 mb-4 text-start">

                    <c:if test="${not empty product.imageUrl}">
                        <div class="text-center mb-3">
                            <img src="${pageContext.request.contextPath}/${fn:escapeXml(product.imageUrl)}" alt="${fn:escapeXml(product.productName)}" class="img-thumbnail" style="width: 80px; height: 80px; object-fit: cover;">
                        </div>
                    </c:if>

                    <div class="d-flex justify-content-between mb-2">
                        <span class="text-muted">Mã sản phẩm:</span>
                        <strong>#${product.productId}</strong>
                    </div>

                    <div class="d-flex justify-content-between mb-2">
                        <span class="text-muted">Tên sản phẩm:</span>
                        <strong><c:out value="${product.productName}" /></strong>
                    </div>

                    <div class="d-flex justify-content-between mb-2">
                        <span class="text-muted">Danh mục:</span>
                        <strong><c:out value="${product.category.categoryName}" /></strong>
                    </div>

                    <div class="d-flex justify-content-between">
                        <span class="text-muted">Thương hiệu:</span>
                        <strong><c:out value="${product.brand.brandName}" /></strong>
                    </div>
                </div>

                <form action="${pageContext.request.contextPath}/product" method="POST">
                    <input type="hidden" name="productDeleteToken" value="${fn:escapeXml(productDeleteToken)}">
                    <input type="hidden" name="action" value="${fn:escapeXml(productAction)}">
                    <input type="hidden" name="id" value="${product.productId}">

                    <div class="d-flex justify-content-center gap-2 pt-3">
                        <a href="${pageContext.request.contextPath}/product?view=list" class="btn btn-light btn-lg px-4 border">Hủy</a>
                        <input type="hidden" name="confirmDelete" value="yes">
                        <button type="submit" class="btn btn-${tone} btn-lg px-4">
                            <i class="bi ${icon} me-1"></i> <c:out value="${submitLabel}"/>
                        </button>
                    </div>
                </form>

            </div>
        </div>
    </div>
</div>

<%@include file="/WEB-INF/include/footer.jsp"%>

