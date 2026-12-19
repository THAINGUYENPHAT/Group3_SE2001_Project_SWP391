<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>

<%@include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen">

<style>
    .profile-sidebar {
        background: #ffffff;
        border-radius: 12px;
        box-shadow: 0 4px 12px rgba(0,0,0,0.05);
    }

    .profile-avatar-circle {
        width: 90px;
        height: 90px;
        border-radius: 50%;
        background: linear-gradient(135deg, #0d6efd, #0dcaf0);
        color: white;
        font-size: 36px;
        font-weight: bold;
        display: flex;
        align-items: center;
        justify-content: center;
        margin: 0 auto;
        box-shadow: 0 4px 10px rgba(13, 110, 253, 0.25);
    }

    .profile-nav .nav-link {
        color: #495057;
        font-weight: 500;
        padding: 12px 16px;
        border-radius: 8px;
        margin-bottom: 6px;
        transition: all 0.2s ease;
    }

    .profile-nav .nav-link:hover {
        background-color: #f8f9fa;
        color: #0d6efd;
    }

    .profile-nav .nav-link.active {
        background-color: #e7f1ff;
        color: #0d6efd;
        font-weight: 600;
    }

    .profile-content-card {
        background: #ffffff;
        border-radius: 12px;
        box-shadow: 0 4px 12px rgba(0,0,0,0.05);
    }

    .input-group-text {
        background-color: #f8f9fa;
        border-right: none;
    }

    .form-control-with-icon {
        border-left: none;
    }

    .form-control-with-icon:focus {
        border-color: #dee2e6;
        box-shadow: none;
    }

    .input-group:focus-within {
        border-radius: 0.375rem;
        box-shadow: 0 0 0 0.25rem rgba(13, 110, 253, 0.25);
    }

    .input-group:focus-within .input-group-text,
    .input-group:focus-within .form-control {
        border-color: #86b7fe;
    }
</style>

<div class="container my-5">
    <div class="row g-4">

        <!-- SIDEBAR -->
        <div class="col-lg-3 col-md-4">
            <div class="profile-sidebar p-4 text-center">

                <div class="profile-avatar-circle mb-3">
                    <c:out value="${requestScope.profileUser.username.substring(0, 1).toUpperCase()}"/>
                </div>

                <h5 class="fw-bold mb-1 text-dark">
                    <c:out value="${profileUser.username}"/>
                </h5>

                <p class="text-muted small mb-2">
                    <i class="bi bi-envelope me-1"></i>
                    <c:out value="${profileUser.email}"/>
                </p>

                <c:choose>
                    <c:when test="${profileUser.accountType eq 'CUSTOMER'}">
                        <span class="badge bg-success-subtle text-success border border-success-subtle rounded-pill px-3 py-2 mb-4">
                            <i class="bi bi-person me-1"></i>Customer
                        </span>
                    </c:when>

                    <c:when test="${profileUser.accountType eq 'EMPLOYEE'}">
                        <span class="badge bg-primary-subtle text-primary border border-primary-subtle rounded-pill px-3 py-2 mb-4">
                            <i class="bi bi-shield-check me-1"></i>
                            <c:choose>
                                <c:when test="${profileUser.admin}">Admin</c:when>
                                <c:when test="${profileUser.staff}">Staff</c:when>
                            </c:choose>
                        </span>
                    </c:when>
                </c:choose>

                <hr class="my-3 text-muted">

                <div class="nav flex-column nav-pills profile-nav"
                     id="v-pills-tab"
                     role="tablist"
                     aria-orientation="vertical">

                    <button class="nav-link text-start active"
                            id="v-pills-profile-tab"
                            data-bs-toggle="pill"
                            data-bs-target="#v-pills-profile"
                            type="button"
                            role="tab">

                        <i class="bi bi-person-gear me-2"></i>
                        Thông tin cá nhân
                    </button>

                    <button class="nav-link text-start"
                            id="v-pills-password-tab"
                            data-bs-toggle="pill"
                            data-bs-target="#v-pills-password"
                            type="button"
                            role="tab">

                        <i class="bi bi-shield-lock me-2"></i>
                        Đổi mật khẩu
                    </button>

                </div>
            </div>
        </div>

        <!-- PROFILE CONTENT -->
        <div class="col-lg-9 col-md-8">
            <div class="profile-content-card p-4 p-md-5">

                <div class="tab-content" id="v-pills-tabContent">

                    <!-- TAB 1: PROFILE -->
                    <div class="tab-pane fade show active"
                         id="v-pills-profile"
                         role="tabpanel">

                        <div class="border-bottom pb-3 mb-4">
                            <h4 class="fw-bold text-dark mb-1">
                                Hồ Sơ Cá Nhân
                            </h4>

                            <p class="text-muted small mb-0">
                                Quản lý và cập nhật thông tin tài khoản của bạn
                            </p>
                        </div>

                        <c:if test="${not empty profileSuccess}">
                            <div class="alert alert-success alert-dismissible fade show"
                                 role="alert">

                                <i class="bi bi-check-circle-fill me-2"></i>
                                <c:out value="${profileSuccess}"/>

                                <button type="button"
                                        class="btn-close"
                                        data-bs-dismiss="alert">
                                </button>
                            </div>
                        </c:if>

                        <c:if test="${not empty profileError}">
                            <div class="alert alert-danger alert-dismissible fade show"
                                 role="alert">

                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <c:out value="${profileError}"/>

                                <button type="button"
                                        class="btn-close"
                                        data-bs-dismiss="alert">
                                </button>
                            </div>
                        </c:if>

                        <form action="${pageContext.request.contextPath}/profile"
                              method="post" data-turbo="false"
                              id="profileForm">

                            <input type="hidden"
                                   name="action"
                                   value="updateProfile">

                            <div class="row g-3">

                                <!-- USERNAME -->
                                <div class="col-md-6 mb-3">
                                    <label class="form-label fw-bold text-secondary">
                                        Tên đăng nhập
                                    </label>

                                    <div class="input-group">
                                        <span class="input-group-text">
                                            <i class="bi bi-person text-muted"></i>
                                        </span>

                                        <input type="text"
                                               class="form-control bg-light"
                                               value="<c:out value='${profileUser.username}'/>"
                                               readonly>
                                    </div>
                                </div>

                                <!-- FULL NAME -->
                                <div class="col-md-6 mb-3">
                                    <label for="fullName" class="form-label fw-bold text-secondary">
                                        Họ và tên <span class="text-danger">*</span>
                                    </label>

                                    <div class="input-group">
                                        <span class="input-group-text">
                                            <i class="bi bi-person text-muted"></i>
                                        </span>

                                        <input type="text"
                                               class="form-control form-control-with-icon"
                                               id="fullName"
                                               name="fullName"
                                               value="<c:out value='${profileUser.fullName}'/>"
                                               maxlength="100"
                                               required>
                                        <div id="fullNameError"
                                             class="text-danger small mt-1 d-none">
                                            Họ và tên không được để trống hoặc chỉ chứa khoảng trắng.
                                        </div>
                                    </div>
                                </div>

                                <!-- EMPLOYEE INFORMATION -->
                                <c:if test="${profileUser.accountType eq 'EMPLOYEE'}">

                                    <!-- EMPLOYEE ID -->
                                    <div class="col-md-6 mb-3">
                                        <label class="form-label fw-bold text-secondary">
                                            Mã nhân viên
                                        </label>

                                        <div class="input-group">
                                            <span class="input-group-text">
                                                <i class="bi bi-person-badge text-muted"></i>
                                            </span>

                                            <input type="text"
                                                   class="form-control bg-light"
                                                   value="<c:out value='${profileUser.employeeId}'/>"
                                                   readonly>
                                        </div>
                                    </div>

                                    <!-- ROLE -->
                                    <div class="col-md-6 mb-3">
                                        <label class="form-label fw-bold text-secondary">
                                            Vai trò
                                        </label>

                                        <div class="input-group">
                                            <span class="input-group-text">
                                                <i class="bi bi-shield-check text-muted"></i>
                                            </span>

                                            <div class="form-control bg-light d-flex align-items-center">
                                                <c:choose>
                                                    <c:when test="${profileUser.admin}">
                                                        Admin
                                                    </c:when>

                                                    <c:when test="${profileUser.staff}">
                                                        Staff
                                                    </c:when>

                                                    <c:otherwise>
                                                        Không xác định
                                                    </c:otherwise>
                                                </c:choose>
                                            </div>
                                        </div>
                                    </div>

                                    <!-- IDENTITY NUMBER -->
                                    <div class="col-md-6 mb-3">
                                        <label for="profileIdentityNumber" class="form-label fw-bold text-secondary">
                                            Số CCCD
                                        </label>

                                        <div class="input-group">
                                            <span class="input-group-text">
                                                <i class="bi bi-card-text text-muted"></i>
                                            </span>

                                            <input type="text" id="profileIdentityNumber"
                                                   aria-describedby="identityNumberHelp"
                                                   class="form-control bg-light"
                                                   value="<c:out value='${profileUser.identityNumber}'/>"
                                                   placeholder="Chưa cập nhật"
                                                   readonly>
                                        </div>
                                        <div id="identityNumberHelp" class="form-text">
                                            Vui lòng liên hệ quản trị viên nếu cần cập nhật số CCCD.
                                        </div>
                                    </div>

                                </c:if>

                                <!-- EMAIL -->
                                <div class="col-md-6 mb-3">
                                    <label for="email"
                                           class="form-label fw-bold text-secondary">

                                        Email
                                        <span class="text-danger">*</span>
                                    </label>

                                    <div class="input-group">
                                        <span class="input-group-text">
                                            <i class="bi bi-envelope text-muted"></i>
                                        </span>

                                        <input type="email"
                                               class="form-control form-control-with-icon"
                                               id="email"
                                               name="email"
                                               value="<c:out value='${profileUser.email}'/>"
                                               maxlength="100"
                                               required>
                                    </div>

                                    <div id="emailError"
                                         class="text-danger small mt-1 d-none">
                                        Email không hợp lệ.
                                    </div>
                                </div>

                                <!-- PHONE -->
                                <div class="col-md-6 mb-3">
                                    <label for="phone"
                                           class="form-label fw-bold text-secondary">

                                        Số điện thoại
                                        <span class="text-danger">*</span>
                                    </label>

                                    <div class="input-group">
                                        <span class="input-group-text">
                                            <i class="bi bi-telephone text-muted"></i>
                                        </span>

                                        <input type="tel"
                                               class="form-control form-control-with-icon"
                                               id="phone"
                                               name="phone"
                                               value="<c:out value='${profileUser.phone}'/>"
                                               pattern="0[35789][0-9]{8}"
                                               minlength="10"
                                               maxlength="10"
                                               required
                                               title="Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 03, 05, 07, 08 hoặc 09">
                                    </div>

                                    <div id="phoneError"
                                         class="text-danger small mt-1 d-none">
                                        Số điện thoại không hợp lệ.
                                    </div>
                                </div>

                                <!-- CUSTOMER ADDRESS -->
                                <c:if test="${profileUser.accountType eq 'CUSTOMER'}">

                                    <div class="col-md-12 mb-3">
                                        <label for="address"
                                               class="form-label fw-bold text-secondary">

                                            Địa chỉ giao hàng mặc định
                                        </label>

                                        <div class="input-group">
                                            <span class="input-group-text">
                                                <i class="bi bi-geo-alt text-muted"></i>
                                            </span>

                                            <textarea id="address"
                                                      name="address"
                                                      class="form-control form-control-with-icon"
                                                      rows="3"><c:out value="${defaultAddress.addressLine}"/></textarea>
                                        </div>
                                    </div>

                                </c:if>

                            </div>

                            <div class="text-end mt-4">
                                <button type="submit"
                                        class="btn btn-primary px-4 py-2 fw-bold rounded-3">

                                    <i class="bi bi-check2-circle me-1"></i>
                                    Lưu thay đổi
                                </button>
                            </div>

                        </form>
                    </div>

                    <!-- TAB 2: CHANGE PASSWORD -->
                    <div class="tab-pane fade"
                         id="v-pills-password"
                         role="tabpanel">

                        <div class="border-bottom pb-3 mb-4">
                            <h4 class="fw-bold text-dark mb-1">
                                Đổi Mật Khẩu
                            </h4>

                            <p class="text-muted small mb-0">
                                Nên sử dụng mật khẩu mạnh gồm chữ cái, chữ số và ký tự đặc biệt
                            </p>
                        </div>

                        <c:if test="${not empty pwdSuccess}">
                            <div class="alert alert-success alert-dismissible fade show"
                                 role="alert">

                                <i class="bi bi-check-circle-fill me-2"></i>
                                <c:out value="${pwdSuccess}"/>

                                <button type="button"
                                        class="btn-close"
                                        data-bs-dismiss="alert">
                                </button>
                            </div>
                        </c:if>

                        <c:if test="${not empty pwdError}">
                            <div class="alert alert-danger alert-dismissible fade show"
                                 role="alert">

                                <i class="bi bi-exclamation-triangle-fill me-2"></i>
                                <c:out value="${pwdError}"/>

                                <button type="button"
                                        class="btn-close"
                                        data-bs-dismiss="alert">
                                </button>
                            </div>
                        </c:if>

                        <form action="${pageContext.request.contextPath}/profile"
                              method="post" data-turbo="false"
                              id="changePasswordForm"
                              style="max-width: 550px;">

                            <input type="hidden"
                                   name="action"
                                   value="changePassword">

                            <!-- OLD PASSWORD -->
                            <div class="mb-3">
                                <label for="oldPassword"
                                       class="form-label fw-bold text-secondary">

                                    Mật khẩu hiện tại
                                    <span class="text-danger">*</span>
                                </label>

                                <div class="input-group">
                                    <span class="input-group-text">
                                        <i class="bi bi-key text-muted"></i>
                                    </span>

                                    <input type="password"
                                           class="form-control form-control-with-icon"
                                           id="oldPassword"
                                           name="oldPassword"
                                           autocomplete="current-password"
                                           required>
                                </div>
                            </div>

                            <!-- NEW PASSWORD -->
                            <div class="mb-3">
                                <label for="newPassword"
                                       class="form-label fw-bold text-secondary">

                                    Mật khẩu mới
                                    <span class="text-danger">*</span>
                                </label>

                                <div class="input-group">
                                    <span class="input-group-text">
                                        <i class="bi bi-lock text-muted"></i>
                                    </span>

                                    <input type="password"
                                           class="form-control form-control-with-icon"
                                           id="newPassword"
                                           name="newPassword"
                                           minlength="6"
                                           maxlength="128"
                                           autocomplete="new-password"
                                           required
                                           placeholder="Từ 6 đến 128 ký tự">
                                </div>

                                <div id="pwdSameError"
                                     class="text-danger small mt-1 d-none">

                                    Mật khẩu mới phải khác mật khẩu hiện tại.
                                </div>
                            </div>

                            <!-- CONFIRM PASSWORD -->
                            <div class="mb-3">
                                <label for="confirmPassword"
                                       class="form-label fw-bold text-secondary">

                                    Xác nhận mật khẩu mới
                                    <span class="text-danger">*</span>
                                </label>

                                <div class="input-group">
                                    <span class="input-group-text">
                                        <i class="bi bi-shield-check text-muted"></i>
                                    </span>

                                    <input type="password"
                                           class="form-control form-control-with-icon"
                                           id="confirmPassword"
                                           name="confirmPassword"
                                           minlength="6"
                                           maxlength="128"
                                           autocomplete="new-password"
                                           required>
                                </div>

                                <div id="pwdMismatchError"
                                     class="text-danger small mt-2 d-none">

                                    <i class="bi bi-x-circle me-1"></i>
                                    Mật khẩu mới và xác nhận mật khẩu không khớp!
                                </div>
                            </div>

                            <div class="mt-4">
                                <button type="submit"
                                        class="btn btn-danger px-4 py-2 fw-bold rounded-3">

                                    <i class="bi bi-arrow-repeat me-1"></i>
                                    Cập nhật mật khẩu
                                </button>
                            </div>

                        </form>
                    </div>

                </div>
            </div>
        </div>

    </div>
</div>

<script>
    (() => {
        function initPage() {

        // ==========================================
        // 1. VALIDATE PROFILE
        // ==========================================

        const profileForm = document.getElementById('profileForm');

        const email = document.getElementById('email');
        const phone = document.getElementById('phone');

        const emailError = document.getElementById('emailError');
        const phoneError = document.getElementById('phoneError');

        const fullName = document.getElementById('fullName');
        const fullNameError = document.getElementById('fullNameError');

        const EMAIL_REGEX =
                /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

        const PHONE_REGEX = /^0[35789]\d{8}$/;

        function validateProfile() {

            const invalidEmail =
                    email.value !== '' && !EMAIL_REGEX.test(email.value);

            const invalidPhone =
                    phone.value !== '' && !PHONE_REGEX.test(phone.value);

            const invalidFullName =
                    fullName.value.trim() === ''
                    || fullName.value.trim().length > 100;

            email.setCustomValidity(
                    invalidEmail ? 'Email không hợp lệ.' : ''
                    );

            phone.setCustomValidity(
                    invalidPhone ? 'Số điện thoại không hợp lệ.' : ''
                    );

            fullName.setCustomValidity(
                    invalidFullName ? 'Họ và tên không hợp lệ.' : ''
                    );

            emailError.classList.toggle('d-none', !invalidEmail);
            phoneError.classList.toggle('d-none', !invalidPhone);
            fullNameError.classList.toggle('d-none', !invalidFullName);
        }

        email.addEventListener('input', validateProfile);
        phone.addEventListener('input', validateProfile);
        fullName.addEventListener('input', validateProfile);

        profileForm.addEventListener('submit', function (e) {

            validateProfile();

            if (!profileForm.checkValidity()) {

                e.preventDefault();
                e.stopPropagation();

                profileForm.reportValidity();
            }
        });

        // ==========================================
        // 2. VALIDATE CHANGE PASSWORD
        // ==========================================

        const pwdForm =
                document.getElementById('changePasswordForm');

        const oldPassword =
                document.getElementById('oldPassword');

        const newPassword =
                document.getElementById('newPassword');

        const confirmPassword =
                document.getElementById('confirmPassword');

        const pwdSameError =
                document.getElementById('pwdSameError');

        const pwdMismatchError =
                document.getElementById('pwdMismatchError');

        function validatePassword() {

            const samePassword =
                    oldPassword.value !== ''
                    && newPassword.value !== ''
                    && oldPassword.value === newPassword.value;

            const mismatch =
                    confirmPassword.value !== ''
                    && newPassword.value !== confirmPassword.value;

            newPassword.setCustomValidity(
                    samePassword
                    ? 'Mật khẩu mới phải khác mật khẩu hiện tại.'
                    : ''
                    );

            confirmPassword.setCustomValidity(
                    mismatch
                    ? 'Mật khẩu xác nhận không khớp.'
                    : ''
                    );

            pwdSameError.classList.toggle('d-none', !samePassword);
            pwdMismatchError.classList.toggle('d-none', !mismatch);
        }

        oldPassword.addEventListener('input', validatePassword);
        newPassword.addEventListener('input', validatePassword);
        confirmPassword.addEventListener('input', validatePassword);

        pwdForm.addEventListener('submit', function (e) {

            validatePassword();

            if (!pwdForm.checkValidity()) {

                e.preventDefault();
                e.stopPropagation();

                pwdForm.reportValidity();
            }
        });

        // ==========================================
        // 3. SHOW PASSWORD TAB AFTER SUBMISSION
        // ==========================================

    <c:if test="${not empty pwdSuccess || not empty pwdError}">
        const pwdTabTrigger = new bootstrap.Tab(
                document.querySelector('#v-pills-password-tab')
                );

        pwdTabTrigger.show();
    </c:if>

        }
        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', initPage, {once: true});
        } else {
            initPage();
        }
    })();
</script>


</div>
<%@include file="/WEB-INF/include/footer.jsp" %>
