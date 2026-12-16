<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="listUrl" value="/staff/customers"/>
<fmt:setLocale value="vi_VN"/>

<div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
    <h3 class="fw-bold text-dark mb-0">Chi tiết khách hàng</h3>
    <a href="${listUrl}" class="btn btn-outline-secondary">
        <i class="bi bi-arrow-left me-1" aria-hidden="true"></i>Quay lại danh sách
    </a>
</div>

<div class="row g-4">
    <div class="col-12 col-lg-4">
        <section class="card-custom p-4 text-center h-100">
            <div class="mx-auto mb-3 d-flex align-items-center justify-content-center bg-primary-subtle text-primary rounded-circle"
                 style="width: 76px; height: 76px;">
                <i class="bi bi-person fs-1" aria-hidden="true"></i>
            </div>
            <h4 class="fw-bold text-break mb-1"><c:out value="${customer.fullName}"/></h4>
            <p class="text-muted mb-3">Khách hàng #${customer.customerId}</p>
            <span class="badge rounded-pill ${customer.active ? 'bg-success-subtle text-success' : 'bg-danger-subtle text-danger'}">
                ${customer.active ? 'Hoạt động' : 'Đã khóa'}
            </span>
        </section>
    </div>
    <div class="col-12 col-lg-8">
        <section class="card-custom h-100">
            <h5 class="fw-semibold p-4 border-bottom mb-0">Thông tin khách hàng</h5>
            <dl class="row gy-4 px-4 py-4 mb-0">
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Họ và tên</dt>
                    <dd class="fw-semibold text-break mb-0"><c:out value="${customer.fullName}"/></dd>
                </div>
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Tên đăng nhập</dt>
                    <dd class="fw-semibold text-break mb-0"><c:out value="${customer.username}"/></dd>
                </div>
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Email</dt>
                    <dd class="fw-semibold text-break mb-0"><c:out value="${customer.email}"/></dd>
                </div>
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Số điện thoại</dt>
                    <dd class="fw-semibold mb-0"><c:out value="${empty customer.phone ? 'Chưa cập nhật' : customer.phone}"/></dd>
                </div>
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Mã tài khoản</dt>
                    <dd class="fw-semibold mb-0">#${customer.accountId}</dd>
                </div>
                <div class="col-12 col-md-6">
                    <dt class="text-muted small fw-medium mb-1">Ngày đăng ký</dt>
                    <dd class="fw-semibold mb-0"><fmt:formatDate value="${customer.createdAt}" pattern="dd/MM/yyyy HH:mm"/></dd>
                </div>
            </dl>
        </section>
    </div>
</div>

<%@include file="/WEB-INF/include/footer.jsp"%>
