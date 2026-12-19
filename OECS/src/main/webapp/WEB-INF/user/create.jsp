
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>

<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen management-form-page">

<div class="container">

    <div class="d-flex justify-content-between align-items-center mb-4">
        <h1>Thêm nhân viên</h1>

    </div>

    <c:if test="${not empty sessionScope.error}">
        <div class="alert alert-danger">
            <c:out value="${sessionScope.error}"/>
        </div>

        <c:remove var="error" scope="session"/>
    </c:if>

    <form action="${pageContext.request.contextPath}/user" method="post">

        <input type="hidden" name="action" value="create">
        <input type="hidden" name="confirmed" value="true" disabled>
        <input type="hidden" name="employeeRole" value="STAFF">

        <div id="usernameField" class="mb-3">
            <label for="username" class="form-label">
                Username
            </label>

            <input type="text"
                   id="username"
                   name="username"
                   class="form-control"
                   minlength="4"
                   maxlength="20"
                   pattern="[A-Za-z0-9_]{4,20}"
                   required>
        </div>

        <div class="mb-3">
            <label for="fullName" class="form-label">Họ và tên</label>

            <input type="text"
                   id="fullName"
                   name="fullName"
                   class="form-control"
                   maxlength="100"
                   required>
        </div>

        <div id="emailField" class="mb-3">
            <label for="email" class="form-label">
                Email
            </label>

            <input type="email"
                   id="email"
                   name="email"
                   class="form-control"
                   maxlength="100"
                   required>
        </div>

        <div class="mb-3">
            <label for="phone" class="form-label">Số điện thoại</label>

            <input type="tel"
                   id="phone"
                   name="phone"
                   class="form-control"
                   maxlength="10"
                   pattern="0[35789][0-9]{8}">
        </div>

        <div class="mb-3">
            <label for="identityNumber" class="form-label">Số CCCD</label>
            <input type="text" id="identityNumber" name="identityNumber" class="form-control"
                   inputmode="numeric" pattern="[0-9]{12}" autocomplete="off" required
                   aria-describedby="identityHelp" title="Số CCCD phải gồm đúng 12 chữ số."
                   placeholder="12 chữ số">
            <div id="identityHelp" class="form-text">
                Bắt buộc nhập đủ 12 chữ số. Không thể sửa CCCD sau khi tạo nhân viên.
            </div>
        </div>

        <script>
        (() => {
            const form = document.getElementById('identityNumber').form;
            form.addEventListener('submit', event => {
                const fields = form.elements;
                const details = [
                    'Vai trò: Nhân viên vận hành',
                    'Họ và tên: ' + fields.fullName.value.trim(),
                    'Số điện thoại: ' + (fields.phone.value || 'Không cung cấp'),
                    'Số CCCD: ' + fields.identityNumber.value
                ];
                details.push('Tên đăng nhập: ' + fields.username.value, 'Email: ' + fields.email.value);
                details.push('', 'Vui lòng đối chiếu CCCD với giấy tờ của nhân viên. Sau khi tạo, bạn không thể sửa số này.');
                fields.confirmed.disabled = !OECSDialog.confirmSubmit(event, details.join('\n'), {
                    title: 'Xác nhận thông tin nhân viên',
                    confirmText: 'Xác nhận tạo',
                    tone: 'primary'
                });
            });
        })();
        </script>

        <div class="management-form-actions"><button type="submit" class="btn btn-primary">
            Lưu nhân viên
        </button>

        <a href="${pageContext.request.contextPath}/user?view=list"
           class="btn btn-secondary">
            Hủy
        </a>

    </div>
</form>

</div>


</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
