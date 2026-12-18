<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>

<%@include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen management-form-page">
<div class="management-page-heading"><div><h1>Thêm danh mục</h1><p>Nhập thông tin và chọn danh mục cha nếu có.</p></div></div>


<div class="row justify-content-center">
    <div class="col-md-9 col-lg-7">

        <div class="card shadow-sm border-0 rounded-4">
            <div class="card-body p-4 p-md-5">



                <c:if test="${not empty errorMessage}">
                    <div class="alert alert-danger" role="alert">
                        <i class="bi bi-exclamation-circle me-2"></i>
                        <c:out value="${errorMessage}"/>
                    </div>
                </c:if>

                <form action="${pageContext.request.contextPath}/category"
                      method="POST">

                    <input type="hidden" name="action" value="create" />

                    <div class="mb-4">
                        <label for="category-name"
                               class="form-label fw-semibold text-dark">
                            Tên Danh Mục <span class="text-danger">*</span>
                        </label>

                        <input type="text"
                               name="name"
                               id="category-name"
                               class="form-control form-control-lg fs-6"
                               placeholder="VD: Điện thoại, Laptop, Phụ kiện..."
                               value="${param.name}"
                               required />
                    </div>

                    <div class="mb-4">
                        <label for="parent-id"
                               class="form-label fw-semibold text-dark">
                            Danh Mục Cha
                        </label>

                        <select name="parentId"
                                id="parent-id"
                                class="form-select form-select-lg fs-6">

                            <option value="">
                                📁 Danh mục gốc (không có danh mục cha)
                            </option>

                            <c:forEach items="${categoryList}" var="category">
                                <option value="${category.categoryId}"
                                    <c:if test="${param.parentId == category.categoryId}">
                                        selected
                                    </c:if>>

                                    <c:choose>
                                        <c:when test="${empty category.parentId}">
                                            📁 <c:out value="${category.categoryName}"/> — Danh mục gốc
                                        </c:when>
                                        <c:otherwise>
                                            ↳ <c:out value="${category.categoryName}"/> — Danh mục con
                                        </c:otherwise>
                                    </c:choose>
                                </option>
                            </c:forEach>

                        </select>

                        <div class="form-text mt-2">
                            <i class="bi bi-info-circle me-1"></i>
                            Chọn danh mục cha nếu đây là danh mục con. Nếu không chọn,
                            danh mục sẽ là danh mục gốc.
                        </div>
                    </div>

                    <div class="d-flex gap-2 pt-3 mt-4 border-top management-form-actions">
                        <button type="submit"
                                class="btn btn-primary btn-lg fs-6 px-4">
                            <i class="bi bi-check-lg me-1"></i>
                            Lưu Danh Mục
                        </button>

                        <a href="${pageContext.request.contextPath}/category?view=list"
                           class="btn btn-light btn-lg fs-6 px-4 border text-muted">
                            Hủy
                        </a>
                    </div>

                </form>

            </div>
        </div>
    </div>
</div>


</div>
<%@include file="/WEB-INF/include/footer.jsp" %>