<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="productPath" value="/product"/>
<c:url var="backToProductList" value="/product">
    <c:param name="view" value="list"/>
    <c:if test="${not empty param.categoryId}">
        <c:param name="categoryId" value="${param.categoryId}"/>
    </c:if>
    <c:if test="${not empty param.search}">
        <c:param name="search" value="${param.search}"/>
    </c:if>
</c:url>
<div class="container py-4">
    <a href="${fn:escapeXml(backToProductList)}" class="text-decoration-none"><i class="bi bi-arrow-left"></i> Danh sách sản phẩm</a>
    <c:choose>
        <c:when test="${detailFailed}">
            <div class="alert alert-danger mt-3" role="alert">Không thể tải chi tiết sản phẩm.
                <c:url var="retryProductDetail" value="/product">
                    <c:param name="view" value="detail"/>
                    <c:param name="id" value="${param.id}"/>
                    <c:if test="${not empty param.categoryId}">
                        <c:param name="categoryId" value="${param.categoryId}"/>
                    </c:if>
                    <c:if test="${not empty param.search}">
                        <c:param name="search" value="${param.search}"/>
                    </c:if>
                </c:url>
                <a class="alert-link" href="${fn:escapeXml(retryProductDetail)}">Thử lại</a>
            </div>
        </c:when>
        <c:otherwise>
            <div class="d-flex flex-wrap gap-2 justify-content-between align-items-center my-3">
                <h1 class="h3 mb-0"><c:out value="${product.productName}"/></h1>
                <div class="d-flex flex-wrap gap-2">
                    <a class="btn btn-outline-primary" href="${pageContext.request.contextPath}/product-sku?productId=${product.productId}">Xem SKU</a>
                    <c:if test="${sessionScope.loggedInUser.admin}">
                        <a class="btn btn-primary" href="${productPath}?view=edit&amp;id=${product.productId}">Chỉnh sửa</a>
                        <c:choose>
                            <c:when test="${product.archived}">
                                <a class="btn btn-outline-primary" href="${productPath}?view=restore&amp;id=${product.productId}"><i class="bi bi-arrow-counterclockwise"></i> Khôi phục</a>
                            </c:when>
                            <c:otherwise>
                                <c:choose>
                                    <c:when test="${product.active}">
                                        <a class="btn btn-outline-secondary" href="${productPath}?view=discontinue&amp;id=${product.productId}"><i class="bi bi-pause-circle"></i> Ngừng kinh doanh</a>
                                    </c:when>
                                    <c:otherwise>
                                        <a class="btn btn-outline-success" href="${productPath}?view=reactivate&amp;id=${product.productId}"><i class="bi bi-play-circle"></i> Kinh doanh trở lại</a>
                                    </c:otherwise>
                                </c:choose>
                                <a class="btn btn-outline-danger" href="${productPath}?view=delete&amp;id=${product.productId}"><i class="bi bi-trash"></i> Xóa sản phẩm</a>
                            </c:otherwise>
                        </c:choose>
                    </c:if>
                </div>
            </div>
            <section class="card border-0 shadow-sm p-4 mb-4">
                <div class="row g-4">
                    <div class="col-md-4">
                        <c:if test="${not empty product.imageUrl}">
                            <img class="img-fluid rounded mb-2" style="max-height:260px;object-fit:contain"
                                 src="${pageContext.request.contextPath}/${fn:escapeXml(product.imageUrl)}" alt="${fn:escapeXml(product.productName)}">
                        </c:if>
                        <div class="d-flex flex-wrap gap-2">
                            <c:forEach items="${gallery}" var="photo">
                                <c:if test="${photo.imageUrl ne product.imageUrl}"><img class="img-thumbnail" width="84" loading="lazy" alt="${fn:escapeXml(photo.altText)}"
                                     src="${pageContext.request.contextPath}/${fn:escapeXml(photo.imageUrl)}"></c:if>
                            </c:forEach>
                            <c:if test="${empty product.imageUrl and empty gallery}">Chưa có ảnh sản phẩm.</c:if>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <c:choose>
                            <c:when test="${product.archived}"><span class="badge bg-secondary">Đã xóa (lưu trữ)</span></c:when>
                            <c:when test="${product.discontinued}"><span class="badge bg-warning text-dark">Ngừng kinh doanh</span></c:when>
                            <c:otherwise><span class="badge bg-success">Đang kinh doanh</span></c:otherwise>
                        </c:choose>
                        <dl class="row mt-3">
                            <dt class="col-sm-4">Model</dt><dd class="col-sm-8"><c:out value="${product.modelCode}" default="—"/></dd>
                            <dt class="col-sm-4">Danh mục</dt><dd class="col-sm-8"><c:out value="${product.category.categoryName}"/></dd>
                            <dt class="col-sm-4">Thương hiệu</dt><dd class="col-sm-8"><c:out value="${product.brand.brandName}"/></dd>
                        </dl>
                        <h2 class="h6">Mô tả</h2>
                        <div style="white-space:pre-wrap" class="text-break"><c:out value="${descriptionText}" default="Chưa có mô tả."/></div>
                    </div>
                </div>
            </section>
            <section class="card border-0 shadow-sm p-4 mb-4">
                <h2 class="h5">Thông số kỹ thuật</h2>
                <c:if test="${empty product.specifications}">Chưa có thông số kỹ thuật.</c:if>
                <dl class="row mb-0">
                    <c:forEach items="${product.specifications}" var="spec">
                        <dt class="col-sm-5 border-top py-2"><c:out value="${spec.attributeName}"/></dt>
                        <dd class="col-sm-7 border-top py-2 mb-0">
                            <c:choose>
                                <c:when test="${spec.booleanValue ne null}">${spec.booleanValue ? 'Có' : 'Không'}</c:when>
                                <c:when test="${spec.numericValue ne null}"><c:out value="${spec.numericValue}"/> <c:out value="${spec.unit}"/></c:when>
                                <c:otherwise><c:out value="${spec.value}"/></c:otherwise>
                            </c:choose>
                        </dd>
                    </c:forEach>
                </dl>
            </section>
            <section class="card border-0 shadow-sm p-4">
                <h2 class="h5">Phiên bản và SKU vật lý</h2>
                <c:if test="${empty variants}">Sản phẩm chưa có phiên bản.</c:if>
                <c:forEach items="${variants}" var="variant">
                    <div class="border-top py-3">
                        <h3 class="h6">Phiên bản #${variant.variantId} · ${variant.active ? 'Hoạt động' : 'Ngừng hoạt động'}</h3>
                        <c:forEach items="${variant.attributeValues}" var="attr">
                            <span class="me-3"><c:out value="${attr.attributeName}"/>: <c:out value="${attr.displayValue}"/></span>
                        </c:forEach>
                        <div class="my-2">Giá <strong><fmt:formatNumber value="${variant.price}" maxFractionDigits="2"/> ₫</strong>
                            · Tồn thực tế ${variant.stockQuantity} · Giữ chỗ ${variant.reservedQuantity}
                            · Hàng lỗi ${variant.defectiveQuantity}
                            · Khả dụng <strong>${variant.availableQuantity}</strong></div>
                        <div class="d-flex gap-2 flex-wrap">
                            <c:forEach items="${variantImages[variant.variantId]}" var="photo">
                                <img class="img-thumbnail" width="72" loading="lazy" alt="${fn:escapeXml(photo.altText)}"
                                     src="${pageContext.request.contextPath}/${fn:escapeXml(photo.imageUrl)}">
                            </c:forEach>
                        </div>
                        <div class="d-flex gap-2 flex-wrap mt-2">
                            <c:if test="${empty variantSkus[variant.variantId]}"><span class="text-muted">Chưa có SKU cho phiên bản này.</span></c:if>
                            <c:forEach items="${variantSkus[variant.variantId]}" var="sku">
                                <span class="border rounded px-2 py-1"><strong><c:out value="${sku.skuCode}"/></strong> · ${sku.active ? 'Hoạt động' : 'Ngừng hoạt động'}</span>
                            </c:forEach>
                        </div>
                    </div>
                </c:forEach>
            </section>
        </c:otherwise>
    </c:choose>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
