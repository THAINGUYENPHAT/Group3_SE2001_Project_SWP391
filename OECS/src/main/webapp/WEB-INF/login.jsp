<%@page contentType="text/html" pageEncoding="UTF-8"%>

<%@include file="/WEB-INF/include/header.jsp" %>

<div class="container my-5">
    <div class="row justify-content-center">
        <div class="col-md-6 col-lg-5 col-xl-4">
            <div class="card shadow-sm border-0 rounded-3">
                <div class="card-body p-4">
                    <div class="text-center mb-4">
                        <h3 class="fw-bold text-primary">
                            Đăng Nhập
                        </h3>
                        <p class="text-muted small">Chào mừng bạn quay trở lại!</p>
                    </div>

                    <c:if test="${not empty errorMessage}">
                        <div class="alert alert-danger alert-dismissible fade show" role="alert">
                            <i class="bi bi-exclamation-triangle-fill me-2"></i><c:out value="${errorMessage}"/>
                            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
                        </div>
                    </c:if>

                    <c:if test="${not empty sessionScope.logoutMessage}">
                        <div class="alert alert-success alert-dismissible fade show" role="alert">
                            <i class="bi bi-check-circle-fill me-2"></i><c:out value="${sessionScope.logoutMessage}"/>
                            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
                        </div>
                        <c:remove var="logoutMessage" scope="session"/>
                    </c:if>

                    <c:if test="${not empty sessionScope.resetPasswordMessage}">
                        <div class="alert alert-success alert-dismissible fade show"
                             role="alert">

                            <i class="bi bi-check-circle-fill me-2"></i>

                            <c:out value="${sessionScope.resetPasswordMessage}"/>

                            <button type="button"
                                    class="btn-close"
                                    data-bs-dismiss="alert"
                                    aria-label="Close">
                            </button>

                        </div>

                        <c:remove var="resetPasswordMessage" scope="session"/>
                    </c:if>

                    <form id="loginForm"
                          action="${pageContext.request.contextPath}/login"
                          method="post">

                        <div class="mb-3">
                            <label for="username" class="form-label fw-semibold">
                                Tên đăng nhập / Email
                            </label>
                            <div class="input-group has-validation">
                                <span class="input-group-text bg-light">
                                    <i class="bi bi-person"></i>
                                </span>
                                <input type="text" class="form-control"
                                       id="username" name="username"
                                       placeholder="Nhập tên đăng nhập hoặc email"
                                       required autofocus>

                                <div class="invalid-feedback">
                                    Vui lòng nhập tên đăng nhập hoặc email.
                                </div>
                            </div>
                        </div>

                        <div class="mb-3">
                            <label for="password" class="form-label fw-semibold">
                                Mật khẩu
                            </label>
                            <div class="input-group has-validation">
                                <span class="input-group-text bg-light">
                                    <i class="bi bi-lock"></i>
                                </span>
                                <input type="password" class="form-control"
                                       id="password" name="password"
                                       placeholder="Nhập mật khẩu"
                                       required minlength="6">

                                <div class="invalid-feedback" id="passwordError">
                                    Vui lòng nhập mật khẩu.
                                </div>
                            </div>
                        </div>

                        <div class="d-flex justify-content-between align-items-center mb-3">

                            <a href="${pageContext.request.contextPath}/forgot-password" class="text-decoration-none small text-primary">Quên mật khẩu?</a>
                        </div>

                        <div class="d-grid mt-4">
                            <button type="submit" class="btn btn-primary fw-bold py-2">
                                <i class="bi bi-box-arrow-in-right me-1"></i> Đăng nhập
                            </button>
                        </div>
                    </form>

                    <hr class="my-4">

                    <div class="text-center small">
                        Chưa có tài khoản? 
                        <a href="${pageContext.request.contextPath}/register" class="fw-bold text-decoration-none text-primary">
                            Đăng ký ngay
                        </a>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>

<script>
    document.addEventListener('DOMContentLoaded', function () {
        const form = document.getElementById('loginForm');
        const username = document.getElementById('username');
        const password = document.getElementById('password');
        const passwordError = document.getElementById('passwordError');

        form.addEventListener('submit', function (event) {
            let valid = true;

            if (username.value.trim() === '') {
                username.classList.add('is-invalid');
                valid = false;
            } else {
                username.classList.remove('is-invalid');
            }

            if (password.value === '') {
                passwordError.textContent = 'Vui lòng nhập mật khẩu.';
                password.classList.add('is-invalid');
                valid = false;
            } else if (password.value.length < 6) {
                passwordError.textContent = 'Mật khẩu phải có ít nhất 6 ký tự.';
                password.classList.add('is-invalid');
                valid = false;
            } else {
                password.classList.remove('is-invalid');
            }

            if (!valid) {
                event.preventDefault();
            }
        });

        username.addEventListener('input', function () {
            username.classList.remove('is-invalid');
        });

        password.addEventListener('input', function () {
            password.classList.remove('is-invalid');
        });
    });
</script>

<%@include file="/WEB-INF/include/footer.jsp" %>