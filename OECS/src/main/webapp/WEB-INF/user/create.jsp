<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<div class="container">

    <div class="d-flex justify-content-between
         align-items-center mb-4">

        <h2>Create Employee Account</h2>

        <a href="${pageContext.request.contextPath}/user?view=list"
           class="btn btn-secondary">

            Back

        </a>

    </div>

    <c:if test="${not empty sessionScope.error}">

        <div class="alert alert-danger">

            <c:out value="${sessionScope.error}"/>

        </div>

        <c:remove var="error" scope="session"/>

    </c:if>

    <form action="${pageContext.request.contextPath}/user"
          method="post">

        <input type="hidden"
               name="action"
               value="create">

        <div class="mb-3">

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

            <label for="fullName" class="form-label">
                Full Name
            </label>

            <input type="text"
                   id="fullName"
                   name="fullName"
                   class="form-control"
                   maxlength="100"
                   required>

        </div>

        <div class="mb-3">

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

            <label for="phone" class="form-label">
                Phone
            </label>

            <input type="tel"
                   id="phone"
                   name="phone"
                   class="form-control"
                   maxlength="10"
                   pattern="0[35789][0-9]{8}">

        </div>

        <div class="mb-3">

            <label for="roleId" class="form-label">
                Role
            </label>

            <select id="roleId"
                    name="roleId"
                    class="form-select"
                    required>

                <option value="">
                    -- Select Role --
                </option>

                <c:forEach var="role" items="${roleList}">

                    <c:if test="${role.roleName eq 'ADMIN'
                                  or role.roleName eq 'STAFF'}">

                        <option value="${role.roleId}">

                            <c:out value="${role.roleName}"/>

                        </option>

                    </c:if>

                </c:forEach>

            </select>

        </div>

        <button type="submit"
                class="btn btn-primary">

            Create Employee

        </button>

        <a href="${pageContext.request.contextPath}/user?view=list"
           class="btn btn-secondary">

            Cancel

        </a>

    </form>

</div>

<%@include file="/WEB-INF/include/footer.jsp"%>