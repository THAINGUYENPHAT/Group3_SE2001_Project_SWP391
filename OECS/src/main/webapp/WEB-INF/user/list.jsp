
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">
            Quản lý nhân viên
        </h3>

        <p class="text-muted fs-7 mb-0">
            Hiển thị và quản lý tài khoản nhân viên trong hệ thống.
        </p>
    </div>

    <a href="${pageContext.request.contextPath}/user?view=create"
       class="btn btn-primary btn-md fw-semibold px-3 py-2 shadow-sm rounded-3">
        <i class="bi bi-person-plus me-1"></i>
        Thêm nhân viên
    </a>
</div>

<%-- Thống kê tài khoản nhân viên --%>
<c:set var="totalEmployees" value="${not empty userList ? fn:length(userList) : 0}" />
<c:set var="activeEmployees" value="${0}" />
<c:set var="lockedEmployees" value="${0}" />

<c:forEach items="${userList}" var="statUser">
    <c:choose>
        <c:when test="${statUser.active}">
            <c:set var="activeEmployees" value="${activeEmployees + 1}" />
        </c:when>
        <c:otherwise>
            <c:set var="lockedEmployees" value="${lockedEmployees + 1}" />
        </c:otherwise>
    </c:choose>
</c:forEach>

<div class="row g-3 mb-4">
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tổng nhân viên</span>
                <span class="badge bg-primary-subtle text-primary rounded-pill">
                    <i class="bi bi-people" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${totalEmployees}</span>
                <span class="text-muted fs-7 ms-2">Nhân viên trong danh sách</span>
            </div>
        </div>
    </div>
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đang hoạt động</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-person-check" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${activeEmployees}</span>
                <span class="text-success fs-7 ms-2">Tài khoản hoạt động</span>
            </div>
        </div>
    </div>
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đã khóa</span>
                <span class="badge bg-danger-subtle text-danger rounded-pill">
                    <i class="bi bi-lock" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${lockedEmployees}</span>
                <span class="text-danger fs-7 ms-2">Tài khoản đã khóa</span>
            </div>
        </div>
    </div>
</div>


<c:if test="${not empty message}">
    <div class="alert alert-success alert-dismissible fade show mb-4" role="alert">
        <i class="bi bi-check-circle me-2"></i>
        <c:out value="${message}"/>

        <button type="button"
                class="btn-close"
                data-bs-dismiss="alert"
                aria-label="Close">
        </button>
    </div>
</c:if>

<c:if test="${not empty error}">
    <div class="alert alert-danger alert-dismissible fade show mb-4" role="alert">
        <i class="bi bi-exclamation-triangle me-2"></i>
        <c:out value="${error}"/>

        <button type="button"
                class="btn-close"
                data-bs-dismiss="alert"
                aria-label="Close">
        </button>
    </div>
</c:if>

<div class="card-custom overflow-hidden">

    <div class="p-3 border-bottom">

        <form action="${pageContext.request.contextPath}/user"
              method="get"
              class="row g-2 align-items-end">

            <input type="hidden" name="view" value="list">

            <!-- Search -->
            <div class="col-12 col-md-6">
                <label class="form-label small fw-semibold">
                    Tìm kiếm
                </label>

                <div class="input-group">
                    <span class="input-group-text bg-light">
                        <i class="bi bi-search"></i>
                    </span>

                    <input type="text"
                           name="keyword"
                           value="<c:out value='${keyword}'/>"
                           class="form-control"
                           placeholder="Username, họ tên, email, SĐT...">
                </div>
            </div>

            <!-- Status -->
            <div class="col-6 col-md-2">
                <label class="form-label small fw-semibold">
                    Trạng thái
                </label>

                <select name="status" class="form-select">

                    <option value="">Tất cả</option>

                    <option value="active"
                            ${status eq 'active' ? 'selected' : ''}>
                        Active
                    </option>

                    <option value="locked"
                            ${status eq 'locked' ? 'selected' : ''}>
                        Locked
                    </option>

                </select>
            </div>

            <!-- Sort -->
            <div class="col-6 col-md-2">
                <label class="form-label small fw-semibold">
                    Sắp xếp
                </label>

                <select name="sort" class="form-select">

                    <option value="newest"
                            ${sort eq 'newest' ? 'selected' : ''}>
                        Mới nhất
                    </option>

                    <option value="oldest"
                            ${sort eq 'oldest' ? 'selected' : ''}>
                        Cũ nhất
                    </option>

                    <option value="username_asc"
                            ${sort eq 'username_asc' ? 'selected' : ''}>
                        Username A-Z
                    </option>

                    <option value="username_desc"
                            ${sort eq 'username_desc' ? 'selected' : ''}>
                        Username Z-A
                    </option>

                </select>
            </div>

            <!-- Buttons -->
            <div class="col-6 col-md-2">
                <div class="d-flex gap-2">

                    <button type="submit"
                            class="btn btn-primary flex-fill">
                        <i class="bi bi-funnel me-1"></i>
                        Lọc
                    </button>

                    <a href="${pageContext.request.contextPath}/user?view=list"
                       class="btn btn-outline-secondary"
                       title="Xóa bộ lọc">
                        <i class="bi bi-arrow-counterclockwise"></i>
                    </a>

                </div>
            </div>

        </form>

    </div>

    <div class="table-responsive">

        <table class="table table-custom align-middle">

            <thead>
                <tr>
                    <th style="width: 50px;">#</th>
                    <th>TÀI KHOẢN</th>
                    <th>EMAIL</th>
                    <th>SỐ ĐIỆN THOẠI</th>
                    <th>VAI TRÒ</th>
                    <th>TRẠNG THÁI</th>
                    <th>NGÀY TẠO</th>
                    <th style="width: 120px;" class="text-end">
                        THAO TÁC
                    </th>
                </tr>
            </thead>

            <tbody>

                <c:choose>

                    <c:when test="${not empty userList}">

                        <c:forEach items="${userList}" var="user">

                            <tr>

                                <!-- Account ID -->
                                <td>
                                    <span class="badge bg-light text-secondary border">
                                        #${user.accountId}
                                    </span>
                                </td>

                                <!-- Username and full name -->
                                <td>
                                    <div class="fw-bold text-dark">
                                        <c:out value="${user.username}"/>
                                    </div>

                                    <div class="text-muted small">
                                        <c:out value="${user.fullName}"/>
                                    </div>
                                </td>

                                <!-- Email -->
                                <td>
                                    <span class="text-muted">
                                        <c:out value="${user.email}"/>
                                    </span>
                                </td>

                                <!-- Phone -->
                                <td>
                                    <c:choose>

                                        <c:when test="${not empty user.phone}">
                                            <span class="text-muted">
                                                <c:out value="${user.phone}"/>
                                            </span>
                                        </c:when>

                                        <c:otherwise>
                                            <span class="text-muted">
                                                Chưa cập nhật
                                            </span>
                                        </c:otherwise>

                                    </c:choose>
                                </td>

                                <!-- Role -->
                                <td>
                                    <span class="badge bg-info-subtle text-info border border-info-subtle">
                                        <i class="bi bi-person-badge me-1"></i>
                                        Staff
                                    </span>
                                </td>

                                <!-- Status -->
                                <td>
                                    <c:choose>

                                        <c:when test="${user.active}">
                                            <span class="badge bg-success-subtle text-success border border-success-subtle">
                                                Active
                                            </span>
                                        </c:when>

                                        <c:otherwise>
                                            <span class="badge bg-danger-subtle text-danger border border-danger-subtle">
                                                Locked
                                            </span>
                                        </c:otherwise>

                                    </c:choose>
                                </td>

                                <!-- Created date -->
                                <td>
                                    <span class="text-muted">
                                        <c:out value="${user.createdAt}"/>
                                    </span>
                                </td>

                                <!-- Lock / Unlock -->
                                <td class="text-end">

                                    <form action="${pageContext.request.contextPath}/user"
                                          method="post"
                                          class="d-inline"
                                          data-confirm="Bạn có chắc muốn ${user.active ? 'khóa' : 'mở khóa'} tài khoản ${fn:escapeXml(user.username)}?"
                                          onsubmit="return window.confirm(this.dataset.confirm)">

                                        <input type="hidden"
                                               name="action"
                                               value="toggleStatus">

                                        <input type="hidden"
                                               name="id"
                                               value="${user.accountId}">

                                        <c:choose>

                                            <c:when test="${user.active}">

                                                <input type="hidden"
                                                       name="active"
                                                       value="false">

                                                <button type="submit"
                                                        class="btn btn-sm btn-light text-danger border rounded-2"
                                                        title="Khóa tài khoản">
                                                    <i class="bi bi-lock"></i>
                                                </button>

                                            </c:when>

                                            <c:otherwise>

                                                <input type="hidden"
                                                       name="active"
                                                       value="true">

                                                <button type="submit"
                                                        class="btn btn-sm btn-light text-success border rounded-2"
                                                        title="Mở khóa tài khoản">
                                                    <i class="bi bi-unlock"></i>
                                                </button>

                                            </c:otherwise>

                                        </c:choose>

                                    </form>

                                </td>

                            </tr>

                        </c:forEach>

                    </c:when>

                    <c:otherwise>

                        <tr>
                            <td colspan="8" class="text-center py-5">

                                <i class="bi bi-people fs-1 text-secondary"></i>

                                <p class="fw-medium mt-2 mb-1">
                                    Không tìm thấy nhân viên nào
                                </p>

                                <small class="text-muted">
                                    Nhấn "Thêm nhân viên" để tạo mới.
                                </small>

                            </td>
                        </tr>

                    </c:otherwise>

                </c:choose>

            </tbody>

        </table>

    </div>

    <div class="p-3 border-top bg-white">
        <span class="text-muted fs-7">
            Hiển thị
            <strong>${not empty userList ? fn:length(userList) : 0}</strong>
            nhân viên
        </span>
    </div>

</div>

<%@include file="/WEB-INF/include/footer.jsp"%>
