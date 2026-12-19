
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
        <div class="mb-3">
            <label for="employeeRole" class="form-label">Vai trò</label>
            <select id="employeeRole" name="employeeRole" class="form-select" required>
                <option value="STAFF">Nhân viên vận hành</option>
                <option value="COURIER">Nhân viên giao hàng</option>
            </select>
            <p id="courierHelp" class="form-text" hidden>Nhân viên giao hàng được phân công bởi Staff/Admin và không cần tài khoản đăng nhập.</p>
        </div>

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
                   inputmode="numeric" pattern="[0-9]{12}" maxlength="12" autocomplete="off"
                   placeholder="12 chữ số">
            <div class="form-text">Không bắt buộc. Có thể cập nhật sau trong danh sách nhân viên.</div>
        </div>

        <script>
        (() => {
            const role = document.getElementById('employeeRole');
            function updateFields() {
                const courier = role.value === 'COURIER';
                for (const id of ['username', 'email']) {
                    document.getElementById(id + 'Field').hidden = courier;
                    const field = document.getElementById(id);
                    field.disabled = courier;
                    field.required = !courier;
                }
                document.getElementById('courierHelp').hidden = !courier;
            }
            role.addEventListener('change', updateFields);
            updateFields();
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
