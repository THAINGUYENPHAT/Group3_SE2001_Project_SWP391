<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<c:set var="managementPath" value="${not empty requestScope['jakarta.servlet.forward.servlet_path'] ? requestScope['jakarta.servlet.forward.servlet_path'] : pageContext.request.servletPath}"/>
<c:set var="managementUser" value="${sessionScope.loggedInUser}"/>
<c:set var="managementName" value="${empty managementUser.fullName ? managementUser.username : managementUser.fullName}"/>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>OECS - ${managementUser.admin ? 'Quản trị hệ thống' : 'Khu vực nhân viên'}</title>
        <link rel="preconnect" href="https://fonts.googleapis.com">
        <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
        <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&amp;display=swap" rel="stylesheet">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/store-layout.css">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/slidebar/css/management-shell.css">
        <script src="${pageContext.request.contextPath}/assets/slidebar/js/management-shell.js" defer></script>
        <script src="${pageContext.request.contextPath}/assets/slidebar/js/management-navigation.js?v=20261217-4" defer></script>
    </head>
    <body class="oecs-management" data-oecs-context-path="${pageContext.request.contextPath}" data-oecs-management-account="${managementUser.accountId}">
        <header class="management-topbar">
            <div class="d-flex align-items-center gap-3">
                <button type="button" class="management-mobile-toggle" id="management-menu-toggle" aria-label="Mở menu" aria-controls="management-sidebar" aria-expanded="false"><i class="bi bi-list" aria-hidden="true"></i></button>
                <a class="management-brand" href="${pageContext.request.contextPath}${managementUser.admin ? '/admin/dashboard' : '/staff/dashboard'}">
                    <span class="management-brand-icon" aria-hidden="true"><svg width="22" height="22" viewBox="0 0 24 24" fill="none"><path d="M12 2L2 7L12 12L22 7L12 2Z" fill="#3b82f6"/><path d="M2 12L12 17L22 12" stroke="#60a5fa" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><path d="M2 17L12 22L22 17" stroke="#93c5fd" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg></span>
                    <span class="management-brand-name">OECS<small>MANAGEMENT</small></span>
                </a>
                <span class="management-tagline">Hệ thống quản lý cửa hàng điện tử</span>
            </div>
            <div class="d-flex align-items-center gap-3">
                <span class="management-role">${managementUser.admin ? 'ADMIN' : 'STAFF'}</span>
                <div class="dropdown">
                    <a class="management-account dropdown-toggle" href="#" data-bs-toggle="dropdown" aria-expanded="false">
                        <span class="management-avatar"><c:out value="${fn:substring(managementName, 0, 1)}"/></span>
                        <span class="management-account-name"><c:out value="${managementName}"/></span>
                    </a>
                    <ul class="dropdown-menu dropdown-menu-dark dropdown-menu-end">
                        <li><a class="dropdown-item" href="${pageContext.request.contextPath}/profile">${managementUser.staff ? 'Hồ sơ nhân viên' : 'Hồ sơ cá nhân'}</a></li>
                        <li><hr class="dropdown-divider"></li>
                        <li><a class="dropdown-item" href="${pageContext.request.contextPath}/logout">Đăng xuất</a></li>
                    </ul>
                </div>
            </div>
        </header>
        <button class="management-overlay" id="management-menu-overlay" type="button" aria-label="Đóng menu"></button>
        <aside class="management-sidebar" id="management-sidebar" aria-label="Menu quản lý">
            <nav class="management-nav">
                <a class="${fn:endsWith(managementPath, '/dashboard') ? 'is-active' : ''}" href="${pageContext.request.contextPath}${managementUser.admin ? '/admin/dashboard' : '/staff/dashboard'}"><i class="bi bi-house-door" aria-hidden="true"></i>Dashboard</a>
                <div class="management-nav-heading">Chức năng</div>
                <c:choose>
                    <c:when test="${managementUser.staff}">
                        <a class="${managementPath eq '/staff/customers' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/customers"><i class="bi bi-people" aria-hidden="true"></i>Quản lý khách hàng</a>
                        <a class="${managementPath eq '/brand' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/brand?view=list"><i class="bi bi-tag" aria-hidden="true"></i>Quản lý thương hiệu</a>
                        <a class="${managementPath eq '/product' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/product?view=list"><i class="bi bi-box-seam" aria-hidden="true"></i>Quản lý sản phẩm</a>
                        <a class="${managementPath eq '/product-sku' or managementPath eq '/sku-bulk' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/product-sku"><i class="bi bi-upc" aria-hidden="true"></i>Quản lý SKU</a>
                        <a class="${managementPath eq '/staff/voucher' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/voucher"><i class="bi bi-ticket-perforated" aria-hidden="true"></i>Quản lý voucher</a>
                        <a class="${managementPath eq '/staff/reviews' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/reviews"><i class="bi bi-star" aria-hidden="true"></i>Quản lý đánh giá sản phẩm</a>
                        <a class="${managementPath eq '/staff/return-exchange' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/return-exchange"><i class="bi bi-arrow-repeat" aria-hidden="true"></i>Quản lý yêu cầu trả hàng</a>
                        <a class="${fn:startsWith(managementPath, '/admin/orders') ? 'is-active' : ''}" href="${pageContext.request.contextPath}/admin/orders"><i class="bi bi-receipt" aria-hidden="true"></i>Quản lý đơn hàng</a>
                        <a class="${managementPath eq '/staff/refunds' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/refunds"><i class="bi bi-cash-coin" aria-hidden="true"></i>Quản lý hoàn tiền</a>
                        <a class="${managementPath eq '/inventory' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/inventory"><i class="bi bi-box2" aria-hidden="true"></i>Quản lý tồn kho</a>
                    </c:when>
                    <c:when test="${managementUser.admin}">
                        <a class="${managementPath eq '/staff/customers' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/customers"><i class="bi bi-people" aria-hidden="true"></i>Quản lý khách hàng</a>
                        <a class="${managementPath eq '/user' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/user"><i class="bi bi-people" aria-hidden="true"></i>Quản lý tài khoản nhân viên</a>
                        <a class="${managementPath eq '/product' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/product?view=list"><i class="bi bi-box-seam" aria-hidden="true"></i>Quản lý sản phẩm</a>
                        <a class="${managementPath eq '/product-sku' or managementPath eq '/sku-bulk' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/product-sku"><i class="bi bi-upc" aria-hidden="true"></i>Quản lý SKU</a>
                        <a class="${managementPath eq '/inventory' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/inventory"><i class="bi bi-box2" aria-hidden="true"></i>Quản lý tồn kho</a>
                        <a class="${managementPath eq '/brand' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/brand?view=list"><i class="bi bi-tag" aria-hidden="true"></i>Quản lý thương hiệu</a>
                        <a class="${managementPath eq '/category' and param.view ne 'variantAttributes' and param.view ne 'specificationAttributes' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/category?view=list"><i class="bi bi-layers" aria-hidden="true"></i>Quản lý danh mục</a>
                        <a class="${managementPath eq '/category' and (param.view eq 'variantAttributes' or param.view eq 'specificationAttributes') ? 'is-active' : ''}" href="${pageContext.request.contextPath}/category?view=specificationAttributes"><i class="bi bi-sliders" aria-hidden="true"></i>Quản lý thuộc tính</a>
                        <a class="${managementPath eq '/staff/voucher' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/voucher"><i class="bi bi-ticket-perforated" aria-hidden="true"></i>Quản lý voucher</a>
                        <a class="${managementPath eq '/staff/reviews' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/reviews"><i class="bi bi-star" aria-hidden="true"></i>Quản lý đánh giá sản phẩm</a>
                        <a class="${fn:startsWith(managementPath, '/admin/report') ? 'is-active' : ''}" href="${pageContext.request.contextPath}/admin/report"><i class="bi bi-bar-chart" aria-hidden="true"></i>Báo cáo</a>
                        <a class="${managementPath eq '/admin/audit-log' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/admin/audit-log"><i class="bi bi-journal-text" aria-hidden="true"></i>Audit Log</a>
                        <a class="${fn:startsWith(managementPath, '/admin/orders') ? 'is-active' : ''}" href="${pageContext.request.contextPath}/admin/orders"><i class="bi bi-receipt" aria-hidden="true"></i>Quản lý đơn hàng</a>
                        <a class="${managementPath eq '/staff/return-exchange' ? 'is-active' : ''}"
                           href="${pageContext.request.contextPath}/staff/return-exchange">
                            <i class="bi bi-arrow-repeat" aria-hidden="true"></i>
                            Quản lý yêu cầu trả hàng
                        </a>
                        <a class="${managementPath eq '/staff/refunds' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/staff/refunds"><i class="bi bi-cash-coin" aria-hidden="true"></i>Quản lý hoàn tiền</a>
                    </c:when>
                </c:choose>
            </nav>
            <div class="management-sidebar-footer">
                <a class="${managementPath eq '/profile' ? 'is-active' : ''}" href="${pageContext.request.contextPath}/profile"><i class="bi bi-person" aria-hidden="true"></i>${managementUser.staff ? 'Hồ sơ nhân viên' : 'Hồ sơ cá nhân'}</a>
                <a href="${pageContext.request.contextPath}/logout"><i class="bi bi-box-arrow-right" aria-hidden="true"></i>Đăng xuất</a>
            </div>
        </aside>
        <main class="management-main">
