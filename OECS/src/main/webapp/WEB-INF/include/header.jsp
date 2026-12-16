<%@page import="model.Account"%>
<%@page import="model.Customer"%>
<%@page import="model.Employee"%>
<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>

<% Account loggedInUser = (Account) session.getAttribute("loggedInUser");%>

<% if (loggedInUser instanceof Employee && ((Employee) loggedInUser).isAdminOrStaff()) { %>
<%@include file="/WEB-INF/slidebar/management-header.jsp"%>
<% } else { %>
<c:set var="oecsNavigationPath" value="${not empty requestScope['jakarta.servlet.forward.servlet_path'] ? requestScope['jakarta.servlet.forward.servlet_path'] : pageContext.request.servletPath}"/>
<c:set var="oecsNavigationPilot" value="${oecsNavigationPath eq '/home' or oecsNavigationPath eq '/' or empty oecsNavigationPath or oecsNavigationPath eq '/guide' or oecsNavigationPath eq '/shop' or (sessionScope.loggedInUser.customer and (oecsNavigationPath eq '/cart' or oecsNavigationPath eq '/my-orders' or oecsNavigationPath eq '/my-orders/detail' or oecsNavigationPath eq '/profile' or oecsNavigationPath eq '/review' or oecsNavigationPath eq '/return-exchange'))}"/>
<!DOCTYPE html>
<html lang="vi">
    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title><c:out value="${pageScope.checkoutTitle}" default="OECS - Brand & Enterprise Management"/></title>

        <link rel="preconnect" href="https://fonts.googleapis.com">
        <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
        <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">

        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/bootstrap.css" data-turbo-track="dynamic">

        <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/store-layout.css" data-turbo-track="dynamic">
        <c:choose>
            <%-- Checkout keeps its own navigation and dialogs while sharing the store header. --%>
            <c:when test="${not empty pageScope.checkoutPage}">
                <link rel="stylesheet" href="${ctx}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css">
                <link rel="stylesheet" href="${ctx}/assets/css/checkout.css?v=3">
                <c:if test="${checkoutPage ne 'checkout'}">
                    <link rel="stylesheet" href="${ctx}/assets/css/${checkoutPage}.css?v=4">
                </c:if>
                <script defer src="${ctx}/assets/js/bootstrap.bundle.js"></script>
                <script type="module" src="${ctx}/assets/js/navigation.js?v=4"></script>
            </c:when>
            <c:otherwise>
                <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.3/font/bootstrap-icons.min.css" data-turbo-track="dynamic">
                <c:choose>
                    <c:when test="${oecsNavigationPilot}">
                        <meta name="turbo-root" content="${pageContext.request.contextPath}/">
                        <meta name="turbo-cache-control" content="no-cache">
                        <meta name="turbo-prefetch" content="false">
                        <script defer src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.js"></script>
                    </c:when>
                    <c:otherwise><meta name="turbo-visit-control" content="reload"></c:otherwise>
                </c:choose>
                <script type="module" src="${pageContext.request.contextPath}/assets/js/oecs-navigation.js?v=8" data-turbo-track="reload"></script>
            </c:otherwise>
        </c:choose>
    </head>
    <body data-turbo="false" data-oecs-context-path="${pageContext.request.contextPath}" data-oecs-store-pilot="${oecsNavigationPilot}">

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
                            <input type="text" name="keyword" id="headerSearchInput" aria-label="Tìm kiếm sản phẩm" class="form-control header-search-input"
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
                                    <a href="#" class="d-flex align-items-center gap-2.5 text-decoration-none text-white p-1 rounded-3" data-bs-toggle="dropdown" aria-label="Menu tài khoản" aria-expanded="false">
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
        <c:if test="${empty pageScope.checkoutPage}"><main class="page-main"></c:if>
<% } %>
