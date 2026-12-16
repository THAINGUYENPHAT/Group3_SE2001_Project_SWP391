<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="listUrl" value="/staff/customers"/>
<fmt:setLocale value="vi_VN"/>

<div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý khách hàng</h3>
        <p class="text-muted mb-0">Tra cứu danh sách và thông tin khách hàng.</p>
    </div>
    <span class="text-muted small"><strong class="text-dark">${fn:length(customerList)}</strong> khách hàng phù hợp</span>
</div>

<div class="row g-3 mb-4">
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
                <span class="text-muted fs-7 fw-medium">Đang hoạt động</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-person-check" aria-hidden="true"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${activeCustomers}" pattern="#,##0"/></span>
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
                <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${lockedCustomers}" pattern="#,##0"/></span>
                <span class="text-danger fs-7 ms-2">Tài khoản đã khóa</span>
            </div>
        </div>
    </div>
</div>

<div class="card-custom overflow-hidden">
    <div class="p-3 border-bottom">
        <form method="get" action="${listUrl}" class="row g-3 align-items-end">
            <input type="hidden" name="view" value="list">
            <div class="col-12 col-lg-5">
                <label for="keyword" class="form-label small fw-semibold">Tìm kiếm</label>
                <div class="input-group">
                    <span class="input-group-text bg-light"><i class="bi bi-search" aria-hidden="true"></i></span>
                    <input id="keyword" type="text" name="keyword"
                           value="<c:out value='${keyword}'/>"
                           class="form-control"
                           placeholder="Họ tên, username, email, SĐT...">
                </div>
            </div>
            <div class="col-6 col-lg-3">
                <label for="status" class="form-label small fw-semibold">Trạng thái</label>
                <select id="status" name="status" class="form-select">
                    <option value="">Tất cả</option>
                    <option value="active" ${status eq 'active' ? 'selected' : ''}>Hoạt động</option>
                    <option value="locked" ${status eq 'locked' ? 'selected' : ''}>Đã khóa</option>
                </select>
            </div>
            <div class="col-6 col-lg-2">
                <label for="sort" class="form-label small fw-semibold">Sắp xếp</label>
                <select id="sort" name="sort" class="form-select">
                    <option value="newest" ${sort eq 'newest' ? 'selected' : ''}>Mới nhất</option>
                    <option value="oldest" ${sort eq 'oldest' ? 'selected' : ''}>Cũ nhất</option>
                    <option value="username_asc" ${sort eq 'username_asc' ? 'selected' : ''}>Username A-Z</option>
                    <option value="username_desc" ${sort eq 'username_desc' ? 'selected' : ''}>Username Z-A</option>
                </select>
            </div>
            <div class="col-12 col-lg-2 d-flex gap-2">
                <button type="submit" class="btn btn-primary flex-fill text-nowrap">
                    <i class="bi bi-funnel me-1" aria-hidden="true"></i>Lọc
                </button>
                <a class="btn btn-outline-secondary" href="${listUrl}" title="Xóa bộ lọc" aria-label="Xóa bộ lọc">
                    <i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>
                </a>
            </div>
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
                            <a href="<c:out value='${detailUrl}'/>" class="btn btn-outline-primary btn-sm text-nowrap">
                                <i class="bi bi-eye me-1" aria-hidden="true"></i>Chi tiết
                            </a>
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

<%@include file="/WEB-INF/include/footer.jsp"%>
