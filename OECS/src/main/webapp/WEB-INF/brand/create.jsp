
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>

<%@include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen management-form-page">
<div class="management-page-heading"><div><h1>Thêm thương hiệu</h1><p>Nhập thông tin thương hiệu mới.</p></div></div>


<div class="row justify-content-center">
    <div class="col-md-8 col-lg-6">

        <div class="card shadow-sm border-0 rounded-4">
            <div class="card-body p-4 p-md-5">


                <form action="${pageContext.request.contextPath}/brand" method="POST">
                    <input type="hidden" name="action" value="create" />

                    <div class="mb-4">
                        <label for="brand-name" class="form-label fw-semibold text-dark">
                            Tên Thương Hiệu <span class="text-danger">*</span>
                        </label>

                        <input type="text"
                               name="name"
                               id="brand-name"
                               class="form-control form-control-lg fs-6"
                               placeholder="VD: Samsung, Apple, Lenovo, Nike..."
                               maxlength="100"
                               value="<c:out value='${param.name}'/>"
                               required />

                        <div class="form-text">Tối đa 100 ký tự.</div>

                        <c:if test="${not empty param.error}">
                            <div class="alert alert-danger small mt-2" role="alert">
                                <c:choose>
                                    <c:when test="${param.error == 'empty'}">
                                        Vui lòng nhập tên thương hiệu.
                                    </c:when>
                                    <c:when test="${param.error == 'length'}">
                                        Tên thương hiệu không được vượt quá 100 ký tự.
                                    </c:when>
                                    <c:when test="${param.error == 'special'}">
                                        Tên thương hiệu chỉ được chứa chữ cái, chữ số và khoảng trắng. Không được chứa ký tự đặc biệt.
                                    </c:when>
                                    <c:when test="${param.error == 'duplicate'}">
                                        Tên thương hiệu đã tồn tại.
                                    </c:when>
                                    <c:when test="${param.error == 'logo'}">
                                        URL logo không hợp lệ hoặc vượt quá giới hạn cho phép.
                                    </c:when>
                                    <c:otherwise>
                                        Không thể lưu thương hiệu. Vui lòng thử lại.
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </c:if>

                    </div>

                    <div class="mb-4">
                        <label for="brand-logo" class="form-label fw-semibold text-dark">Đường Dẫn Logo (URL)</label>
                        <div class="input-group">
                            <span class="input-group-text bg-light border-end-0"><i class="bi bi-link-45deg"></i></span>
                            <input type="url"
                                   name="logoUrl"
                                   id="brand-logo"
                                   class="form-control form-control-lg fs-6 border-start-0 ps-0"
                                   placeholder="https://example.com/logo.png" />
                        </div>
                        <div class="form-text mt-2"><i class="bi bi-info-circle me-1"></i>Dán URL hình ảnh đại diện thương hiệu vào đây.</div>
                    </div>

                    <div class="d-flex gap-2 pt-3 mt-4 border-top management-form-actions">
                        <button type="submit" class="btn btn-primary btn-lg fs-6 px-4">
                            Lưu Thương Hiệu
                        </button>
                        <a href="${pageContext.request.contextPath}/brand?view=list" class="btn btn-light btn-lg fs-6 px-4 border text-muted">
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
