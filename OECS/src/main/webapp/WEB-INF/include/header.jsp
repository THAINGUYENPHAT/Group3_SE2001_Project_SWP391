<%@page import="model.Account"%>
<%@page import="model.Customer"%>
<%@page import="model.Employee"%>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>

<% Account loggedInUser = (Account) session.getAttribute("loggedInUser");%>

<% if (loggedInUser instanceof Employee && ((Employee) loggedInUser).isAdminOrStaff()) { %>
<%@include file="/WEB-INF/slidebar/management-header.jsp"%>
<% } else { %>
<%-- S04.1: Opt-in Turbo for storefront and audited customer order/return pages. --%>
<c:set var="oecsNavigationPath" value="${not empty requestScope['jakarta.servlet.forward.servlet_path'] ? requestScope['jakarta.servlet.forward.servlet_path'] : pageContext.request.servletPath}"/>
<c:set var="oecsCustomerNavigation" value="${sessionScope.loggedInUser.customer and (oecsNavigationPath eq '/profile' or (oecsNavigationPath eq '/review' and (empty param.view or param.view eq 'create' or param.view eq 'edit' or param.view eq 'delete')) or oecsNavigationPath eq '/my-orders' or oecsNavigationPath eq '/my-orders/detail' or (oecsNavigationPath eq '/return-exchange' and (empty param.view or param.view eq 'create' or param.view eq 'list' or param.view eq 'detail')))}"/>
<c:set var="oecsNavigationPilot" value="${oecsNavigationPath eq '/home' or oecsNavigationPath eq '/guide' or oecsNavigationPath eq '/shop' or oecsNavigationPath eq '/cart' or empty oecsNavigationPath or oecsCustomerNavigation}"/>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>OECS - Brand & Enterprise Management</title>

        <link rel="preconnect" href="https://fonts.googleapis.com">
        <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
        <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">

        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.css" data-turbo-track="dynamic">
        <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css" data-turbo-track="dynamic">

        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/store-layout.css" data-turbo-track="dynamic">
        <c:choose>
            <c:when test="${oecsNavigationPilot}">
                <meta name="turbo-root" content="${pageContext.request.contextPath}/">
                <meta name="turbo-cache-control" content="no-cache">
                <meta name="turbo-prefetch" content="false">
                <script defer src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.js"></script>
                <script defer src="${pageContext.request.contextPath}/assets/js/checkout.js?v=4"></script>
                <script type="module" src="${pageContext.request.contextPath}/assets/js/oecs-navigation.js?v=6" data-turbo-track="reload"></script>
            </c:when>
            <c:otherwise>
                <meta name="turbo-visit-control" content="reload">
            </c:otherwise>
        </c:choose>
    </head>
    <body data-turbo="false" data-oecs-context-path="${pageContext.request.contextPath}">

        <div class="top-subbar d-none d-md-block">
            <div class="container-fluid px-4 px-lg-5">
                <div class="d-flex justify-content-between align-items-center">
                    <div class="d-flex align-items-center gap-3">
                        <i class="bi bi-hdd-network text-secondary"></i> Server Node: <strong class="text-light">VN-CTO-01</strong>
                    </div>
                    <div class="d-flex align-items-center gap-3">
                        <span class="text-secondary">
                            <i class="bi bi-geo-alt-fill text-primary me-1"></i>
                            Khu vực: <strong class="text-light">Cần Thơ HQ</strong>
                        </span><!--Headquarters => trụ sở chính-->
                        <span class="text-secondary">|</span>

                        <a href="${pageContext.request.contextPath}/guide">
                            <i class="bi bi-question-circle me-1"></i>Hướng dẫn
                        </a>

                    </div>
                </div>
            </div>
        </div>

        <header class="app-header">
            <div class="container-fluid px-4 px-lg-5">
                <div class="d-flex align-items-center justify-content-between gap-3">

                    <div class="d-flex align-items-center gap-3">
                        <a class="brand-logo-header d-flex align-items-center gap-3 text-decoration-none" href="${pageContext.request.contextPath}/home">
                            <div class="d-flex align-items-center justify-content-center shadow-sm flex-shrink-0"
                                 style="width: 40px; height: 40px; border-radius: 10px; background: rgba(37, 99, 235, 0.18); border: 1px solid rgba(59, 130, 246, 0.35);">
                                <svg width="22" height="22" viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg">
                                <path d="M12 2L2 7L12 12L22 7L12 2Z" fill="#3B82F6"/>
                                <path d="M2 17L12 22L22 17" stroke="#60A5FA" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                                <path d="M2 12L12 17L22 12" stroke="#93C5FD" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                                </svg>
                            </div>

                            <div class="d-flex flex-column justify-content-center">
                                <span class="fw-bold text-white lh-1" style="font-size: 1.25rem; letter-spacing: 0.2px;">OECS</span>
                                <span class="fw-semibold" style="font-size: 0.6rem; letter-spacing: 1.2px; margin-top: 4px; color: #94a3b8;">MANAGEMENT</span>
                            </div>
                        </a>

                        <c:choose>


                            <c:when test="${sessionScope.loggedInUser.accountType eq 'EMPLOYEE'}">

                                <div class="dropdown d-none d-lg-block ms-2">

                                    <button class="btn btn-menu-category d-flex align-items-center gap-2"
                                            type="button"
                                            data-bs-toggle="dropdown"
                                            aria-expanded="false">

                                        <i class="bi bi-grid-3x3-gap-fill text-primary"></i>
                                        <span>Phân hệ Quản trị</span>
                                        <i class="bi bi-chevron-down fs-8 text-secondary"></i>

                                    </button>

                                    <ul class="dropdown-menu dropdown-menu-dark shadow-lg border-secondary mt-2 p-2"
                                        style="min-width: 270px;">

                                        <c:if test="${sessionScope.loggedInUser.roleId eq 1}">
                                            <li>
                                                <hr class="dropdown-divider border-secondary my-1">
                                            </li>

                                            <li>
                                                <h6 class="dropdown-header text-uppercase text-muted fw-bold">
                                                    Quản lý kinh doanh
                                                </h6>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/product">

                                                    <i class="bi bi-box-seam text-success me-2"></i>
                                                    Quản lý Sản phẩm

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/category">

                                                    <i class="bi bi-diagram-3 text-warning me-2"></i>
                                                    Quản lý Danh mục

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/brand">

                                                    <i class="bi bi-tags text-primary me-2"></i>
                                                    Quản lý Thương hiệu

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/inventory">

                                                    <i class="bi bi-boxes text-info me-2"></i>
                                                    Quản lý Kho hàng

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/voucher">

                                                    <i class="bi bi-ticket-perforated text-warning me-2"></i>
                                                    Quản lý Voucher

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/reviews">
                                                    <i class="bi bi-chat-square-text text-info me-2"></i>
                                                    Quản lý đánh giá &amp; bình luận
                                                </a>
                                            </li>


                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/return-exchange">

                                                    <i class="bi bi-arrow-left-right text-warning me-2"></i>
                                                    Quản lý yêu cầu trả hàng

                                                </a>
                                            </li>
                                            <li>
                                                <h6 class="dropdown-header text-uppercase text-muted fw-bold"
                                                    style="font-size: 0.7rem;">
                                                    Tổng quan
                                                </h6>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/admin/dashboard">
                                                    <i class="bi bi-speedometer2 text-primary me-2"></i>
                                                    Dashboard Báo cáo
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/admin/report">
                                                    <i class="bi bi-file-earmark-bar-graph text-info me-2"></i>
                                                    Thống kê & Báo cáo
                                                </a>
                                            </li>

                                            <li>
                                                <hr class="dropdown-divider border-secondary my-1">
                                            </li>

                                            <li>
                                                <h6 class="dropdown-header text-uppercase text-muted fw-bold"
                                                    style="font-size: 0.7rem;">
                                                    Quản trị hệ thống
                                                </h6>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/user">
                                                    <i class="bi bi-people text-info me-2"></i>
                                                    Quản lý Người dùng
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/admin/audit-log">
                                                    <i class="bi bi-journal-text text-warning me-2"></i>
                                                    Audit Log
                                                </a>
                                            </li>

                                        </c:if>


                                        <c:if test="${sessionScope.loggedInUser.roleId eq 2}">

                                            <li>
                                                <h6 class="dropdown-header text-uppercase text-muted fw-bold"
                                                    style="font-size: 0.7rem;">
                                                    Kinh doanh
                                                </h6>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/admin/orders">
                                                    <i class="bi bi-receipt text-danger me-2"></i>
                                                    Quản lý Đơn hàng
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/voucher">
                                                    <i class="bi bi-ticket-perforated text-warning me-2"></i>
                                                    Quản lý Voucher
                                                </a>
                                            </li>

                                            <li>
                                                <hr class="dropdown-divider border-secondary my-1">
                                            </li>

                                            <li>
                                                <h6 class="dropdown-header text-uppercase text-muted fw-bold"
                                                    style="font-size: 0.7rem;">
                                                    Sản phẩm
                                                </h6>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/product">
                                                    <i class="bi bi-box-seam text-success me-2"></i>
                                                    Quản lý Sản phẩm
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/inventory">

                                                    <i class="bi bi-boxes text-info me-2"></i>
                                                    Xem tồn kho và lịch sử

                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/category">
                                                    <i class="bi bi-diagram-3 text-warning me-2"></i>
                                                    Quản lý Danh mục
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/brand">
                                                    <i class="bi bi-tags text-primary me-2"></i>
                                                    Quản lý Thương hiệu
                                                </a>
                                            </li>

                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/banner">
                                                    <i class="bi bi-images text-info me-2"></i>
                                                    Quản lý Banner
                                                </a>
                                            </li>


                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/reviews">
                                                    <i class="bi bi-chat-square-text text-info me-2"></i>
                                                    Quản lý đánh giá &amp; bình luận
                                                </a>
                                            </li>


                                            <li>
                                                <a class="dropdown-item rounded-2 py-2"
                                                   href="${pageContext.request.contextPath}/staff/return-exchange">
                                                    <i class="bi bi-arrow-left-right text-warning me-2"></i>
                                                    Quản lý yêu cầu trả hàng
                                                </a>
                                            </li>



                                        </c:if>

                                        <li>
                                            <hr class="dropdown-divider border-secondary my-1">
                                        </li>

                                        <li>
                                            <h6 class="dropdown-header text-uppercase text-muted fw-bold"
                                                style="font-size: 0.7rem;">
                                                Xem giao diện Web
                                            </h6>
                                        </li>

                                        <li>
                                            <a class="dropdown-item rounded-2 py-2"
                                               href="${pageContext.request.contextPath}/shop">
                                                <i class="bi bi-shop text-light me-2"></i>
                                                Cửa hàng (Shop)
                                            </a>
                                        </li>

                                    </ul>

                                </div>

                            </c:when>

                        </c:choose>
                    </div>

                    <div class="header-search-wrapper d-none d-md-block flex-grow-1 px-3">
                        <form action="${pageContext.request.contextPath}/shop" method="GET" class="position-relative mb-0">
                            <i class="bi bi-search position-absolute text-secondary" style="left: 14px; top: 50%; transform: translateY(-50%);"></i>
                            <input type="text" name="keyword" id="headerSearchInput" class="form-control header-search-input"
                                   placeholder="Tìm kiếm tên, danh mục..." autocomplete="off"
                                   value="<c:out value='${param.keyword}' />">
                            <span class="search-shortcut-badge">Enter ↵</span>

                            <div id="searchSuggestions" aria-live="polite" class="search-suggestions d-none"></div>
                        </form>
                        <div class="search-quick-tags">
                            <span class="text-secondary me-1"><i class="bi bi-lightning-charge-fill text-warning"></i> Nhanh:</span>
                            <a href="${pageContext.request.contextPath}/shop?keyword=Apple">Apple</a>
                            <a href="${pageContext.request.contextPath}/shop?keyword=Samsung">Samsung</a>
                            <a href="${pageContext.request.contextPath}/shop?keyword=Lenovo">Lenovo</a>
                        </div>
                    </div>

                    <div class="d-flex align-items-center gap-2.5">

                        <c:if test="${sessionScope.loggedInUser.customer}">
                            <a href="${pageContext.request.contextPath}/cart"
                               class="header-icon-btn me-2"
                               title="Giỏ hàng"
                               aria-label="Giỏ hàng">
                                <i class="bi bi-cart3 fs-5"></i>
                            </a>
                        </c:if>

                        <c:if test="${not empty sessionScope.loggedInUser
                                      and sessionScope.loggedInUser.customer}">

                              <div class="notification-wrapper">
                                  <button type="button"
                                          id="notificationBell"
                                          aria-controls="notificationPanel"
                                          class="header-icon-btn"
                                          title="Thông báo đơn hàng"
                                          aria-label="Thông báo đơn hàng"
                                          aria-expanded="false">
                                      <i class="bi bi-bell-fill fs-6"></i>
                                      <span id="notificationBadge"
                                            class="header-icon-badge"
                                            hidden>0</span>
                                  </button>

                                  <div id="notificationPanel"
                                       class="notification-panel"
                                       hidden>
                                      <div class="notification-panel-header">
                                          <strong>Thông báo</strong>
                                          <span id="notificationTotal"></span>
                                      </div>

                                      <p id="notificationError" class="notification-empty text-danger mb-0" role="alert" hidden></p>
                                      <div id="notificationList"
                                           class="notification-list">
                                          <p class="notification-empty">
                                              Đang tải thông báo...
                                          </p>
                                      </div>
                                  </div>
                              </div>
                        </c:if>


                        <div class="vr bg-secondary opacity-25 mx-1" style="height: 28px;"></div>

                        <c:choose>
                            <c:when test="${empty sessionScope.loggedInUser}">
                                <a class="text-white text-decoration-none fs-6 fw-medium me-1 ms-1" href="${pageContext.request.contextPath}/login">Đăng nhập</a>
                            </c:when>
                            <c:otherwise>
                                <div class="dropdown">
                                    <a href="#" class="d-flex align-items-center gap-2.5 text-decoration-none text-white p-1 rounded-3" data-bs-toggle="dropdown">
                                        <div class="position-relative">
                                            <div class="bg-primary text-white fw-bold rounded-circle d-flex align-items-center justify-content-center shadow-sm" style="width: 38px; height: 38px; font-size: 0.95rem;">
                                                ${sessionScope.loggedInUser.username.substring(0, 1).toUpperCase()}
                                            </div>
                                            <span class="position-absolute bottom-0 end-0 p-1 bg-success border border-2 border-dark rounded-circle"></span>
                                        </div>
                                        <div class="d-none d-sm-block text-start" style="line-height: 1.2;">
                                            <div class="fw-semibold fs-7">${sessionScope.loggedInUser.username}</div>
                                        </div>
                                        <i class="bi bi-chevron-down text-secondary fs-8 d-none d-sm-inline ms-1"></i>
                                    </a>
                                    <ul class="dropdown-menu dropdown-menu-end dropdown-menu-dark shadow-lg border-secondary mt-2">
                                        <li><a class="dropdown-item py-2" href="${pageContext.request.contextPath}/profile"><i class="bi bi-person me-2"></i>Hồ sơ cá nhân</a></li>
                                            <c:if test="${sessionScope.loggedInUser.customer}">
                                            <li>
                                                <a class="dropdown-item py-2"
                                                   href="${pageContext.request.contextPath}/my-orders">
                                                    <i class="bi bi-clock-history me-2"></i>Lịch sử mua hàng
                                                </a>
                                            </li>
                                            <li>
                                                <a class="dropdown-item py-2"
                                                   href="${pageContext.request.contextPath}/review?view=list">
                                                    <i class="bi bi-star me-2"></i>
                                                    Lịch sử đánh giá
                                                </a>
                                            </li>
                                        </c:if>
                                        <li><hr class="dropdown-divider border-secondary"></li>
                                        <li><a class="dropdown-item py-2 text-danger" href="${pageContext.request.contextPath}/logout"><i class="bi bi-box-arrow-right me-2"></i>Đăng xuất</a></li>
                                    </ul>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </div>

                </div>
            </div>
        </header>
<<<<<<< HEAD
        <script>
            (() => {
            function escapeHTML(str) {
                if (!str)
                    return '';
                return String(str).replace(/[&<>'"]/g, function (tag) {
                    const charsToReplace = {
                        '&': '&amp;',
                        '<': '&lt;',
                        '>': '&gt;',
                        "'": '&#39;',
                        '"': '&quot;'
                    };
                    return charsToReplace[tag] || tag;
                });
            }

                const searchInput = document.getElementById('headerSearchInput');
                const searchSuggestions = document.getElementById('searchSuggestions');
                if (!searchInput || !searchSuggestions) return;
                let timeoutId = null;
                let revision = 0;
                const lifecycle = new AbortController();
                const signal = lifecycle.signal;
                document.addEventListener('turbo:before-render', () => {
                    ++revision;
                    clearTimeout(timeoutId);
                    lifecycle.abort();
                }, {once: true, signal});
                function searchNotice(message) {
                    const notice = document.createElement('div');
                    notice.className = 'suggestion-empty';
                    notice.textContent = message;
                    searchSuggestions.replaceChildren(notice);
                    searchSuggestions.classList.remove('d-none');
                }
                searchInput.form.addEventListener('submit', function (event) {
                    if (!searchInput.value.trim()) {
                        event.preventDefault();
                        searchNotice('Vui lòng nhập từ khóa tìm kiếm.');
                        searchInput.focus();
                    }
                });

                searchInput.addEventListener('input', function () {
                    const keyword = this.value.trim();
                    const current = ++revision;
                    clearTimeout(timeoutId);
                    searchSuggestions.classList.add('d-none');

                    if (keyword.length < 2) {
                        searchSuggestions.classList.add('d-none');
                        return;
                    }

                    timeoutId = setTimeout(() => {
                        fetch(`${pageContext.request.contextPath}/api/search?q=` + encodeURIComponent(keyword), {signal})
                                .then(response => {
                                    if (!response.ok) throw new Error(String(response.status));
                                    return response.json();
                                })
                                .then(data => {
                                    if (current !== revision) return;
                                    searchSuggestions.innerHTML = '';

                                    if (data.length === 0) {
                                        searchSuggestions.innerHTML = '<div class="suggestion-empty">Không tìm thấy sản phẩm nào!</div>';
                                    } else {
                                        data.forEach(item => {
                                            const priceStr = item.price > 0
                                                    ? new Intl.NumberFormat('vi-VN').format(item.price) + ' ₫'
                                                    : 'Liên hệ';

                                            const safeName = escapeHTML(item.name);

                                            let imageHtml = '';
                                            if (item.imageUrl && item.imageUrl.trim() !== '') {
                                                const safeImgUrl = escapeHTML(item.imageUrl);
                                                imageHtml = `<img src="${pageContext.request.contextPath}/\${safeImgUrl}" alt="\${safeName}" style="width: 100%; height: 100%; object-fit: contain; border-radius: 4px;">`;
                                            } else {
                                                imageHtml = `<i class="bi bi-box-seam fs-5 text-secondary"></i>`;
                                            }

                                            const html = `
                                <a href="${pageContext.request.contextPath}/shop?action=detail&id=\${item.id}" class="suggestion-item">
                                    <div class="suggestion-img d-flex align-items-center justify-content-center bg-light border p-1">
                                        \${imageHtml}
                                    </div>
                                    <div class="suggestion-info">
                                        <span class="suggestion-name">\${safeName}</span>
                                        <span class="suggestion-price">\${priceStr}</span>
                                    </div>
                                </a>
                                `;
                                            searchSuggestions.insertAdjacentHTML('beforeend', html);
                                        });
                                    }
                                    searchSuggestions.classList.remove('d-none');
                                })
                                .catch(err => {
                                    if (current !== revision) return;
                                    searchNotice(err.message === '400'
                                            ? 'Vui lòng nhập từ khóa có chữ hoặc số.'
                                            : 'Không thể tải gợi ý. Vui lòng thử lại hoặc nhấn Enter để tìm kiếm.');
                                });
                    }, 300);
                });

                document.addEventListener('click', function (e) {
                    if (!searchInput.contains(e.target) && !searchSuggestions.contains(e.target)) {
                        ++revision;
                        clearTimeout(timeoutId);
                        searchSuggestions.classList.add('d-none');
                    }
                }, {signal});

                document.addEventListener('keydown', function (e) {
                    if (e.ctrlKey && e.key === 'k') {
                        e.preventDefault();
                        searchInput.focus();
                    }
                }, {signal});
            })();
        </script>
        <c:if test="${not empty sessionScope.loggedInUser
                      and sessionScope.loggedInUser.customer}">
              <script>
                  (() => {
                      const contextPath = '${pageContext.request.contextPath}';
                      const bell = document.getElementById('notificationBell');
                      const panel = document.getElementById('notificationPanel');
                      const badge = document.getElementById('notificationBadge');
                      const list = document.getElementById('notificationList');
                      const total = document.getElementById('notificationTotal');
                      const errorMessage = document.getElementById('notificationError');
                      if (!bell || !panel || !badge || !list || !total || !errorMessage) return;
                      const lifecycle = new AbortController();
                      const signal = lifecycle.signal;
                      document.addEventListener('turbo:before-render', () => lifecycle.abort(), {once: true, signal});

                      function showError(error) {
                          if (signal.aborted) return;
                          errorMessage.textContent = error.message || 'Không tải được thông báo. Vui lòng thử lại.';
                          errorMessage.hidden = false;
                      }

                      async function requestJson(url, options = {}) {
                          const response = await fetch(url, {credentials: 'same-origin', ...options, signal});
                          if (signal.aborted) throw new Error('Trang đã thay đổi.');
                          if (response.status === 401 || response.redirected) {
                              window.location.href = contextPath + '/login';
                              throw new Error('Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
                          }
                          let data;
                          try {
                              data = await response.json();
                          } catch (error) {
                              throw new Error('Không tải được thông báo. Vui lòng thử lại.');
                          }
                          if (signal.aborted) throw new Error('Trang đã thay đổi.');
                          if (!response.ok) throw new Error(data.error || 'Không xử lý được thông báo. Vui lòng thử lại.');
                          return data;
                      }

                      async function loadCount() {
                          const data = await requestJson(contextPath + '/notification?action=count');
                          const count = Number(data.count) || 0;
                          badge.textContent = count > 99 ? '99+' : String(count);
                          badge.hidden = count === 0;
                          total.textContent = count > 0 ? count + ' chưa đọc' : '';
                      }

                      async function loadList() {
                          const loading = document.createElement('p');
                          loading.className = 'notification-empty';
                          loading.textContent = 'Đang tải thông báo...';
                          list.replaceChildren(loading);
                          let notifications;
                          try {
                              notifications = await requestJson(contextPath + '/notification?action=list');
                          } catch (error) {
                              list.replaceChildren();
                              throw error;
                          }
                          list.replaceChildren();
                          if (notifications.length === 0) {
                              const empty = document.createElement('p');
                              empty.className = 'notification-empty';
                              empty.textContent = 'Bạn chưa có thông báo nào.';
                              list.appendChild(empty);
                              return;
                          }
                          notifications.forEach(notification => {
                              const item = document.createElement('button');
                              item.type = 'button';
                              item.className = 'notification-item' + (notification.read ? '' : ' unread');
                              const title = document.createElement('span');
                              title.className = 'notification-item-title';
                              title.textContent = notification.title || 'Thông báo';
                              const message = document.createElement('span');
                              message.className = 'notification-item-message';
                              message.textContent = notification.message || '';
                              const time = document.createElement('span');
                              time.className = 'notification-item-time';
                              time.textContent = notification.createdAt || '';
                              item.append(title, message, time);

                              item.addEventListener('click', async () => {
                                  if (item.disabled) return;
                                  item.disabled = true;
                                  errorMessage.hidden = true;
                                  try {
                                      if (!notification.read) {
                                          const result = await requestJson(contextPath + '/notification', {
                                              method: 'POST',
                                              headers: {
                                                  'Content-Type': 'application/x-www-form-urlencoded',
                                                  'X-Requested-With': 'XMLHttpRequest'
                                              },
                                              body: new URLSearchParams({action: 'read', id: String(notification.id)}).toString()
                                          });
                                          if (result.success !== true) throw new Error('Chưa đánh dấu được thông báo đã đọc.');
                                          notification.read = true;
                                          item.classList.remove('unread');
                                      }
                                      if (signal.aborted) return;
                                      if (notification.orderId != null) {
                                          const orderUrl = contextPath + '/my-orders/detail?id=' + encodeURIComponent(notification.orderId);
                                          if (window.Turbo?.visit && document.querySelector('script[src*="/oecs-navigation.js"]')) {
                                              panel.hidden = true;
                                              bell.setAttribute('aria-expanded', 'false');
                                              window.Turbo.visit(orderUrl);
                                          } else {
                                              window.location.href = orderUrl;
                                          }
                                      } else {
                                          await Promise.all([loadList(), loadCount()]);
                                      }
                                  } catch (error) {
                                      showError(error);
                                  } finally {
                                      item.disabled = false;
                                  }
                              });
                              list.appendChild(item);
                          });
                      }

                      bell.addEventListener('click', async () => {
                          const isOpening = panel.hidden;
                          panel.hidden = !isOpening;
                          bell.setAttribute('aria-expanded', String(isOpening));
                          if (isOpening) {
                              errorMessage.hidden = true;
                              try {
                                  await Promise.all([loadList(), loadCount()]);
                              } catch (error) {
                                  showError(error);
                              }
                          }
                      });
                      document.addEventListener('click', event => {
                          if (!event.target.closest('.notification-wrapper')) {
                              panel.hidden = true;
                              bell.setAttribute('aria-expanded', 'false');
                          }
                      }, {signal});
                      loadCount().catch(showError);
                  })();
              </script>
=======
        <c:if test="${empty orderPage and empty sessionScope.loggedInUser}">
            <script type="module">
                import { initStoreHeader } from '${pageContext.request.contextPath}/assets/js/store-header.js';
                initStoreHeader('${pageContext.request.contextPath}', new AbortController().signal);
            </script>
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
        </c:if>
        <main class="page-main">
<% } %>
<c:if test="${empty orderPage and not empty sessionScope.loggedInUser}">
    <%-- Enter the order flow from any signed-in page, including the management sidebar. --%>
    <span hidden data-order-entry data-layout="${sessionScope.loggedInUser.customer ? 'store' : 'management'}"
          data-account="${sessionScope.loggedInUser.accountId}"></span>
    <script type="module" src="${pageContext.request.contextPath}/assets/js/navigation.js?v=2"></script>
</c:if>
