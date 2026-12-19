<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">

<c:url var="listUrl" value="/staff/customers"/>
<fmt:setLocale value="vi_VN"/>

<div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4 management-page-heading">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý khách hàng</h3>
        <p class="text-muted mb-0">Tra cứu danh sách và thông tin khách hàng.</p>
    </div>
</div>

<div class="row g-3 mb-4 management-summary">
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tổng khách hàng</span>
                <span class="badge bg-primary-subtle text-primary rounded-pill">
                    <i class="bi bi-people" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${totalCustomers}" pattern="#,##0"/></span>
                <span class="text-muted fs-7 ms-2">Khách hàng trong hệ thống</span>
            </div>
        </div>
    </div>
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đăng ký hôm nay</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-person-plus" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${registeredToday}" pattern="#,##0"/></span>
                <span class="text-muted fs-7 ms-2">Khách hàng mới</span>
            </div>
        </div>
    </div>
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đăng ký tháng này</span>
                <span class="badge bg-info-subtle text-info rounded-pill">
                    <i class="bi bi-calendar3" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${registeredThisMonth}" pattern="#,##0"/></span>
                <span class="text-muted fs-7 ms-2">Khách hàng mới</span>
            </div>
        </div>
    </div>
</div>

<div class="card-custom overflow-hidden">
    <div class="p-3 border-bottom">
        <form method="get" action="${listUrl}" class="management-filters">
<input type="hidden" name="view" value="list">
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input id="keyword" type="search" name="keyword"
                           value="<c:out value='${keyword}'/>"
                           class="form-control"
                           placeholder="Họ tên, username, email, SĐT..."></span></label><label class="management-filter-field"><span>Trạng thái</span><select id="status" name="status" class="form-select">
                    <option value="">Tất cả</option>
                    <option value="active" ${status eq 'active' ? 'selected' : ''}>Hoạt động</option>
                    <option value="locked" ${status eq 'locked' ? 'selected' : ''}>Đã khóa</option>
                </select></label><label class="management-filter-field"><span>Sắp xếp</span><select id="sort" name="sort" class="form-select">
                    <option value="newest" ${sort eq 'newest' ? 'selected' : ''}>Mới nhất</option>
                    <option value="oldest" ${sort eq 'oldest' ? 'selected' : ''}>Cũ nhất</option>
                    <option value="username_asc" ${sort eq 'username_asc' ? 'selected' : ''}>Username A-Z</option>
                    <option value="username_desc" ${sort eq 'username_desc' ? 'selected' : ''}>Username Z-A</option>
                </select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${listUrl}"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
    </div>

    <div class="table-responsive">
        <table class="table table-custom align-middle mb-0">
            <thead>
                <tr>
                    <th scope="col">Mã KH</th>
                    <th scope="col">Khách hàng</th>
                    <th scope="col">Email</th>
                    <th scope="col">Số điện thoại</th>
                    <th scope="col">Ngày tạo</th>
                    <th scope="col">Trạng thái</th>
                    <th scope="col" class="text-end">Thao tác</th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="customer" items="${customerList}">
                    <c:url var="detailUrl" value="/staff/customers">
                        <c:param name="view" value="detail"/>
                        <c:param name="id" value="${customer.accountId}"/>
                    </c:url>
                    <tr>
                        <td class="text-nowrap fw-semibold">#${customer.customerId}</td>
                        <td>
                            <div class="fw-semibold"><c:out value="${customer.fullName}"/></div>
                            <div class="small text-muted"><c:out value="${customer.username}"/></div>
                        </td>
                        <td class="text-break"><c:out value="${customer.email}"/></td>
                        <td class="text-nowrap"><c:out value="${empty customer.phone ? '—' : customer.phone}"/></td>
                        <td class="text-nowrap"><fmt:formatDate value="${customer.createdAt}" pattern="dd/MM/yyyy"/></td>
                        <td>
                            <span class="badge rounded-pill text-nowrap ${customer.active ? 'bg-success-subtle text-success' : 'bg-danger-subtle text-danger'}">
                                ${customer.active ? 'Hoạt động' : 'Đã khóa'}
                            </span>
                        </td>
                        <td class="text-end">
                            <a href="<c:out value='${detailUrl}'/>" class="btn btn-outline-primary btn-sm text-nowrap management-action" title="Xem chi tiết" aria-label="Xem chi tiết"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Xem chi tiết</span></a>
                        </td>
                    </tr>
                </c:forEach>
                <c:if test="${empty customerList}">
                    <tr>
                        <td colspan="7" class="text-center text-muted py-5">
                            <i class="bi bi-people fs-3 d-block mb-2" aria-hidden="true"></i>
                            Không tìm thấy khách hàng phù hợp.
                        </td>
                    </tr>
                </c:if>
            </tbody>
        </table>
    </div>
</div>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
