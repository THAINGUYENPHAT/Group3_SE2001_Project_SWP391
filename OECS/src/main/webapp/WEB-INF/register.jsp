<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@include file="/WEB-INF/include/header.jsp" %>

<div class="container my-5">
    <div class="row justify-content-center">
        <div class="col-md-6 col-lg-5">
            <div class="card shadow-sm border-0 rounded-3">
                <div class="card-body p-4">

                    <h3 class="card-title text-center fw-bold text-primary mb-4">
                        Đăng Ký Tài Khoản
                    </h3>

                    <c:if test="${not empty errorMessage}">
                        <div class="alert alert-danger alert-dismissible fade show"
                             role="alert">
                            <i class="bi bi-exclamation-triangle-fill me-2"></i>
                            <c:out value="${errorMessage}"/>
                            <button type="button" class="btn-close"
                                    data-bs-dismiss="alert" aria-label="Close">
                            </button>
                        </div>
                    </c:if>

                    <form action="${pageContext.request.contextPath}/register"
                          method="post" id="registerForm">

                        <!-- Username -->
                        <div class="mb-3">
                            <label for="username" class="form-label fw-bold">
                                Tên đăng nhập
                                <span class="text-danger">*</span>
                            </label>

                            <input type="text" class="form-control"
                                   id="username" name="username"
                                   value="<c:out value='${param.username}'/>"
                                   minlength="4" maxlength="20"
                                   pattern="[a-zA-Z0-9_]{4,20}"
                                   required
                                   placeholder="Ví dụ: phat_user">

                            <div class="invalid-feedback" id="usernameError">
                                Tên đăng nhập không hợp lệ.
                            </div>
                        </div>

                        <!-- Full Name -->
                        <div class="mb-3">
                            <label for="fullName" class="form-label fw-bold">
                                Họ và tên
                                <span class="text-danger">*</span>
                            </label>

                            <input type="text" class="form-control"
                                   id="fullName" name="fullName"
                                   value="<c:out value='${param.fullName}'/>"
                                   maxlength="100" required
                                   placeholder="Nhập họ và tên">

                            <div class="invalid-feedback" id="fullNameError">
                                Họ và tên không hợp lệ.
                            </div>
                        </div>

                        <!-- Email -->
                        <div class="mb-3">
                            <label for="email" class="form-label fw-bold">
                                Email
                                <span class="text-danger">*</span>
                            </label>

                            <input type="email" class="form-control"
                                   id="email" name="email"
                                   value="<c:out value='${param.email}'/>"
                                   maxlength="100" required
                                   placeholder="example@gmail.com">

                            <div class="invalid-feedback" id="emailError">
                                Email không hợp lệ.
                            </div>
                        </div>

                        <!-- Phone -->
                        <div class="mb-3">
                            <label for="phone" class="form-label fw-bold">
                                Số điện thoại
                                <span class="text-danger">*</span>
                            </label>

                            <input type="tel" class="form-control"
                                   id="phone" name="phone"
                                   value="<c:out value='${param.phone}'/>"
                                   pattern="0[35789][0-9]{8}"
                                   minlength="10" maxlength="10"
                                   required
                                   placeholder="090xxxxxxx">

                            <div class="invalid-feedback" id="phoneError">
                                Số điện thoại không hợp lệ.
                            </div>
                        </div>

                        <!-- Password -->
                        <div class="mb-3">
                            <label for="password" class="form-label fw-bold">
                                Mật khẩu
                                <span class="text-danger">*</span>
                            </label>

                            <input type="password" class="form-control"
                                   id="password" name="password"
                                   minlength="6" maxlength="128"
                                   required
                                   placeholder="Tối thiểu 6 ký tự">

                            <div class="invalid-feedback" id="passwordError">
                                Mật khẩu không hợp lệ.
                            </div>
                        </div>

                        <!-- Confirm Password -->
                        <div class="mb-3">
                            <label for="confirmPassword" class="form-label fw-bold">
                                Xác nhận mật khẩu
                                <span class="text-danger">*</span>
                            </label>

                            <input type="password" class="form-control"
                                   id="confirmPassword" name="confirmPassword"
                                   maxlength="128" required
                                   placeholder="Nhập lại mật khẩu">

                            <div class="invalid-feedback" id="confirmPasswordError">
                                Mật khẩu xác nhận không trùng khớp.
                            </div>
                        </div>

                        <div class="d-grid gap-2 mt-4">
                            <button type="submit"
                                    class="btn btn-success btn-lg fs-6 fw-bold">
                                <i class="bi bi-person-plus-fill me-1"></i>
                                Đăng Ký
                            </button>
                        </div>

                    </form>

                    <div class="text-center mt-4 pt-2 border-top">
                        <span class="text-muted">Đã có tài khoản?</span>

                        <a href="${pageContext.request.contextPath}/login"
                           class="text-decoration-none fw-bold">
                            Đăng nhập ngay
                        </a>
                    </div>

                </div>
            </div>
        </div>
    </div>
</div>

<script>
    document.addEventListener('DOMContentLoaded', function () {

        const form = document.getElementById('registerForm');

        const username = document.getElementById('username');
        const fullName = document.getElementById('fullName');
        const email = document.getElementById('email');
        const phone = document.getElementById('phone');
        const password = document.getElementById('password');
        const confirmPassword = document.getElementById('confirmPassword');

        function validateForm() {

            let valid = true;

            // Validate username.
            if (username.value.trim() === '') {
                showError(username, 'Vui lòng nhập tên đăng nhập.');
                valid = false;
            } else if (!/^[a-zA-Z0-9_]{4,20}$/.test(username.value.trim())) {
                showError(username,
                        'Tên đăng nhập phải có từ 4 đến 20 ký tự, chỉ gồm chữ cái, số và dấu gạch dưới.');
                valid = false;
            } else {
                clearError(username);
            }

            // Validate full name.
            if (fullName.value.trim() === '') {
                showError(fullName, 'Vui lòng nhập họ và tên.');
                valid = false;
            } else if (fullName.value.trim().length > 100) {
                showError(fullName, 'Họ và tên không được vượt quá 100 ký tự.');
                valid = false;
            } else {
                clearError(fullName);
            }

            // Validate email.
            if (email.value.trim() === '') {
                showError(email, 'Vui lòng nhập email.');
                valid = false;
            } else if (email.value.trim().length > 100
                    || !/^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(email.value.trim())) {
                showError(email, 'Email không hợp lệ.');
                valid = false;
            } else {
                clearError(email);
            }

            // Validate phone.
            if (phone.value.trim() === '') {
                showError(phone, 'Vui lòng nhập số điện thoại.');
                valid = false;
            } else if (!/^0[35789][0-9]{8}$/.test(phone.value.trim())) {
                showError(phone,
                        'Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 03, 05, 07, 08 hoặc 09.');
                valid = false;
            } else {
                clearError(phone);
            }

            // Validate password.
            if (password.value === '') {
                showError(password, 'Vui lòng nhập mật khẩu.');
                valid = false;
            } else if (password.value.length < 6 || password.value.length > 128) {
                showError(password, 'Mật khẩu phải có từ 6 đến 128 ký tự.');
                valid = false;
            } else {
                clearError(password);
            }

            // Validate confirm password.
            if (confirmPassword.value === '') {
                showError(confirmPassword, 'Vui lòng xác nhận mật khẩu.');
                valid = false;
            } else if (password.value !== confirmPassword.value) {
                showError(confirmPassword, 'Mật khẩu xác nhận không trùng khớp.');
                valid = false;
            } else {
                clearError(confirmPassword);
            }

            return valid;
        }

        function showError(input, message) {
            input.classList.add('is-invalid');
            document.getElementById(input.id + 'Error').textContent = message;
        }

        function clearError(input) {
            input.classList.remove('is-invalid');
        }

        // Validate before submitting.
        form.addEventListener('submit', function (event) {

            username.value = username.value.trim();
            fullName.value = fullName.value.trim();
            email.value = email.value.trim();
            phone.value = phone.value.trim();

            if (!validateForm()) {
                event.preventDefault();

                const firstInvalid = form.querySelector('.is-invalid');

                if (firstInvalid) {
                    firstInvalid.focus();
                }
            }
        });

        // Revalidate when the user corrects invalid input.
        form.querySelectorAll('input').forEach(function (input) {

            input.addEventListener('input', function () {

                if (form.querySelector('.is-invalid')) {
                    validateForm();
                }
            });
        });
    });
</script>

<%@include file="/WEB-INF/include/footer.jsp" %>
