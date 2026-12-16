<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>

    </main>

    <style>

        .oecs-footer {
            background: #111827;
            color: #cbd5e1;

            border-top: 1px solid #263449;

            padding: 30px 0 0;
        }

        .oecs-footer .container {
            max-width: 1440px;
        }

        .footer-content {
            display: grid;
            grid-template-columns: 2fr 1fr 1fr;
            gap: 40px;

            padding-bottom: 28px;
        }

        .footer-brand {
            display: inline-flex;
            align-items: center;
            gap: 12px;

            color: #ffffff;
            text-decoration: none;

            margin-bottom: 14px;
        }

        .footer-brand:hover {
            color: #ffffff;
        }

        .footer-brand-icon {
            display: flex;
            align-items: center;
            justify-content: center;

            width: 44px;
            height: 44px;

            background: #1b3157;
            color: #60a5fa;

            border: 1px solid #294d80;
            border-radius: 12px;

            font-size: 23px;
        }

        .footer-brand-name {
            font-size: 22px;
            font-weight: 800;
            line-height: 1.2;
        }

        .footer-brand-subtitle {
            display: block;
            font-size: 10px;
            font-weight: 600;
            letter-spacing: 1.8px;
            color: #94a3b8;
        }

        .footer-description {
            color: #94a3b8;
            font-size: 14px;
            line-height: 1.7;

            margin: 0;

            max-width: 340px;
        }

        .footer-heading {
            color: #ffffff;
            font-size: 14px;
            font-weight: 700;

            margin-bottom: 16px;
        }

        .footer-links {
            display: flex;
            flex-direction: column;
            align-items: flex-start;
            gap: 10px;
        }

        .footer-links a {
            color: #a8b6cb;
            font-size: 13px;
            text-decoration: none;

            transition: color 0.2s ease;
        }

        .footer-links a:hover {
            color: #60a5fa;
        }

        .footer-links a:focus-visible,
        .footer-brand:focus-visible {
            outline: 2px solid #60a5fa;
            outline-offset: 4px;
        }

        .footer-bottom {
            display: flex;
            align-items: center;
            justify-content: space-between;
            gap: 15px;

            padding: 16px 0;

            border-top: 1px solid #293548;
        }

        .footer-copyright {
            color: #94a3b8;
            font-size: 13px;

            margin: 0;
        }

        .footer-system {
            color: #94a3b8;
            font-size: 12px;
        }

        .oecs-footer-management {
            padding: 0;
        }

        .oecs-footer-management .footer-bottom {
            border-top: none;
        }

        @media (max-width: 767px) {

            .oecs-footer {
                padding-top: 24px;
            }

            .footer-content {
                grid-template-columns: repeat(2, minmax(0, 1fr));
                gap: 24px;
            }

            .footer-about {
                grid-column: 1 / -1;
            }

            .footer-bottom {
                flex-direction: column;
                align-items: center;
                gap: 7px;

                text-align: center;
            }

            .oecs-footer-management {
                padding-top: 0;
            }
        }

    </style>

    <footer class="oecs-footer mt-auto ${not empty sessionScope.loggedInUser and not sessionScope.loggedInUser.customer ? 'oecs-footer-management' : ''}">

        <div class="container">

            <c:if test="${empty sessionScope.loggedInUser or sessionScope.loggedInUser.customer}">

                <div class="footer-content">

                    <div class="footer-about">

                        <a href="${pageContext.request.contextPath}/home"
                           class="footer-brand">

                            <span class="footer-brand-icon">
                                <i class="bi bi-layers-half"></i>
                            </span>

                            <span class="footer-brand-name">

                                OECS

                                <span class="footer-brand-subtitle">
                                    MANAGEMENT
                                </span>

                            </span>

                        </a>

                        <p class="footer-description">
                            Hệ thống cửa hàng điện tử trực tuyến,
                            cung cấp các sản phẩm công nghệ chính hãng.
                        </p>

                    </div>

                    <div>

                        <div class="footer-heading">
                            Khám phá
                        </div>

                        <div class="footer-links">

                            <a href="${pageContext.request.contextPath}/home">
                                Trang chủ
                            </a>

                            <a href="${pageContext.request.contextPath}/shop">
                                Sản phẩm
                            </a>

                        </div>

                    </div>

                    <div>

                        <div class="footer-heading">
                            Tài khoản
                        </div>

                        <div class="footer-links">

                            <c:choose>

                                <c:when test="${empty sessionScope.loggedInUser}">

                                    <a href="${pageContext.request.contextPath}/login">
                                        Đăng nhập
                                    </a>

                                    <a href="${pageContext.request.contextPath}/register">
                                        Đăng ký
                                    </a>

                                </c:when>

                                <c:otherwise>

                                    <a href="${pageContext.request.contextPath}/profile">
                                        Hồ sơ cá nhân
                                    </a>

                                    <a href="${pageContext.request.contextPath}/cart">
                                        Giỏ hàng
                                    </a>

                                    <a href="${pageContext.request.contextPath}/my-orders">
                                        Đơn hàng của tôi
                                    </a>

                                </c:otherwise>

                            </c:choose>

                        </div>

                    </div>

                </div>

            </c:if>

            <div class="footer-bottom">

                <p class="footer-copyright">
                    &copy; 2026 OECS Store Management.
                </p>

                <span class="footer-system">
                    Online Electronics Commerce System
                </span>

            </div>

        </div>

    </footer>

    <c:if test="${not oecsNavigationPilot}">
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.js"
                data-turbo-eval="false"></script>
    </c:if>

</body>
</html>