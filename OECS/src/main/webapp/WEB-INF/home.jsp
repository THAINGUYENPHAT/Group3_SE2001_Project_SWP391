<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<c:set var="orderLayout" value="${not empty sessionScope.loggedInUser and not sessionScope.loggedInUser.customer ? 'management' : 'store'}"/>
<c:set var="orderPage" value="home"/>
<c:set var="orderTitle" value="Trang chủ"/>
<%@include file="/WEB-INF/include/order-header.jspf"%>

<style>

    /* HOME LAYOUT */

    .home-page {
        min-height: 100vh;
        padding: 36px 0 50px;

        background-color: #09142d;

        background-image:
            linear-gradient(
                135deg,
                rgba(5, 15, 35, 0.15),
                rgba(10, 24, 54, 0.35)
            ),
            url("${pageContext.request.contextPath}/assets/images/home-background.png");

        background-size: cover;
        background-position: center;
        background-repeat: no-repeat;
        background-attachment: fixed;

        color: #14213d;
    }

    .home-page .container {
        max-width: 1440px;
    }

    /* PAGE INTRODUCTION */

    .home-intro {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 20px;

        padding: 8px 0 18px;
        margin-bottom: 26px;
    }

    .home-title {
        font-size: clamp(28px, 3vw, 40px);
        font-weight: 800;
        letter-spacing: -1.2px;
        line-height: 1.2;

        color: #ffffff;

        margin: 0 0 8px;
    }

    .home-subtitle {
        font-size: 15px;
        color: #abbcda;
        margin: 0;
    }

    /* COMMON SECTIONS */

    .home-section {
        margin-bottom: 34px;
    }

    .section-header {
        display: flex;
        justify-content: space-between;
        align-items: center;
        gap: 16px;

        margin-bottom: 18px;
    }

    .section-title {
        font-size: 25px;
        font-weight: 750;
        letter-spacing: -0.5px;

        color: #ffffff;
        margin: 0;
    }

    .section-link {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: 9px;

        padding: 10px 16px;

        border: 1px solid rgba(125, 170, 255, 0.24);
        border-radius: 9px;

        background: rgba(69, 131, 255, 0.12);
        color: #b7d5ff;

        font-size: 14px;
        font-weight: 650;
        white-space: nowrap;
        text-decoration: none;

        transition: background 0.2s ease,
                    color 0.2s ease,
                    border-color 0.2s ease;
    }

    .section-link:hover {
        background: #2563eb;
        color: #ffffff;
        border-color: #2563eb;
    }

    /* CATEGORY GRID */

    .category-grid {
        display: grid;
        grid-template-columns: repeat(6, minmax(0, 1fr));
        gap: 14px;
    }

    .category-card {
        position: relative;
        isolation: isolate;

        display: flex;
        align-items: center;

        min-height: 160px;
        padding: 18px;

        overflow: hidden;

        background: var(--category-color);
        color: #14213d;

        border: 1px solid rgba(255, 255, 255, 0.25);
        border-radius: 16px;

        box-shadow: 0 5px 20px rgba(0, 0, 0, 0.12);

        text-decoration: none;

        transition: transform 0.2s ease,
                    box-shadow 0.2s ease;
    }

    .category-card::before {
        content: "";

        position: absolute;
        inset: 0 0 0 25%;
        z-index: -2;

        background-image: var(--category-image);
        background-size: cover;
        background-position: center;

        opacity: 0.95;

        -webkit-mask-image: linear-gradient(
            to right,
            transparent 0%,
            black 65%
        );

        mask-image: linear-gradient(
            to right,
            transparent 0%,
            black 65%
        );

        transition: transform 0.3s ease;
    }

    .category-card::after {
        content: "";

        position: absolute;
        inset: 0;
        z-index: -1;

        background: linear-gradient(
            90deg,
            var(--category-color) 0%,
            var(--category-color) 28%,
            transparent 100%
        );
    }

    .category-card:hover {
        transform: translateY(-5px);

        box-shadow:
            0 12px 28px rgba(0, 0, 0, 0.25),
            0 0 18px rgba(80, 140, 255, 0.22);

        color: #14213d;
    }

    .category-card:hover::before {
        transform: scale(1.07);
    }

    .category-content {
        position: relative;
        z-index: 2;
    }

    .category-name {
        font-size: 16px;
        font-weight: 750;
        line-height: 1.3;

        color: #101c33;

        margin-bottom: 15px;
    }

    .category-arrow {
        display: flex;
        align-items: center;
        justify-content: center;

        width: 34px;
        height: 34px;

        background: white;
        color: #1764ed;

        border-radius: 50%;

        box-shadow: 0 3px 10px rgba(20, 40, 80, 0.08);

        transition: transform 0.2s ease;
    }

    .category-card:hover .category-arrow {
        transform: translateX(4px);
    }

    /* CATEGORY COLORS AND IMAGES */

    .category-phone {
        --category-color: #b6d7ff;
        --category-image: url("https://images.unsplash.com/photo-1511707171634-5f897ff02aa9?auto=format&fit=crop&w=700&q=80");
    }

    .category-laptop {
        --category-color: #d9ceff;
        --category-image: url("https://images.unsplash.com/photo-1496181133206-80ce9b88a853?auto=format&fit=crop&w=700&q=80");
    }

    .category-accessory {
        --category-color: #a9e8e0;
        --category-image: url("https://images.unsplash.com/photo-1606220945770-b5b6c2c55bf1?auto=format&fit=crop&w=700&q=80");
    }

    .category-watch {
        --category-color: #ffdda2;
        --category-image: url("https://images.unsplash.com/photo-1546868871-7041f2a55e12?auto=format&fit=crop&w=700&q=80");
    }

    .category-headphone {
        --category-color: #ffc5da;
        --category-image: url("https://images.unsplash.com/photo-1505740420928-5e560c06d30e?auto=format&fit=crop&w=700&q=80");
    }

    .category-camera {
        --category-color: #c9d3f5;
        --category-image: url("https://images.unsplash.com/photo-1516035069371-29a1b244cc32?auto=format&fit=crop&w=700&q=80");
    }

    /* PRODUCT CARDS */

    .product-card {
        display: flex;
        flex-direction: column;

        height: 100%;
        padding: 12px;

        background: #ffffff;

        border: 1px solid rgba(255, 255, 255, 0.2);
        border-radius: 17px;

        overflow: hidden;
        text-decoration: none;

        box-shadow: 0 8px 25px rgba(0, 0, 0, 0.16);

        transition: transform 0.2s ease,
                    box-shadow 0.2s ease,
                    border-color 0.2s ease;
    }

    .product-card:hover {
        transform: translateY(-5px);

        border-color: #75a8ff;

        box-shadow:
            0 12px 30px rgba(0, 0, 0, 0.23),
            0 0 16px rgba(73, 133, 255, 0.25);
    }

    .product-image {
        display: flex;
        align-items: center;
        justify-content: center;

        height: 210px;

        background: linear-gradient(
            145deg,
            #f8faff,
            #e9eef8
        );

        border-radius: 12px;

        overflow: hidden;

        color: #a4b1c6;
        font-size: 42px;
    }

    .product-image img {
        width: 100%;
        height: 100%;

        padding: 16px;

        object-fit: contain;
        mix-blend-mode: multiply;

        transition: transform 0.3s ease;
    }

    .product-card:hover .product-image img {
        transform: scale(1.06);
    }

    .product-info {
        display: flex;
        flex-direction: column;
        justify-content: center;

        flex: 1;

        padding: 12px 6px 7px;
    }

    .product-brand {
        display: flex;
        align-items: center;
        flex-wrap: wrap;
        gap: 6px;

        font-size: 12px;
        font-weight: 600;

        color: #54739e;

        margin-bottom: 4px;
    }

    .product-name {
        font-size: 16px;
        font-weight: 750;
        line-height: 1.4;

        color: #101e38;

        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;

        overflow: hidden;
    }
    .product-model {
        margin-top: 5px;
        color: #718096;
        font-size: 11px;
    }

    .product-price {
        margin-top: 8px;
        color: #1769e0;
        font-size: 15px;
        font-weight: 750;
    }

    .product-rating {
        margin-top: 8px;
        color: #52647c;
        font-size: 12px;
    }

    .product-discount {
        display: flex;
        align-items: center;
        gap: 6px;
        color: #64748b;
        font-size: 12px;
    }

    .product-discount span {
        color: #b42318;
        background: #fff0ed;
        border-radius: 4px;
        padding: 2px 5px;
        font-weight: 700;
    }

    .product-rating span {
        color: #e6a400;
    }

    .product-sold {
        margin-top: 3px;
        color: #52647c;
        font-size: 12px;
    }

    .product-config {
        margin-top: 8px;
        padding-top: 7px;
        border-top: 1px solid #e7edf5;
    }

    .product-config-label {
        margin-bottom: 4px;
        color: #54739e;
        font-size: 10px;
        font-weight: 700;
        text-transform: uppercase;
    }

    .product-config-list {
        display: flex;
        flex-wrap: wrap;
        gap: 4px;
    }

    .product-config-item {
        padding: 3px 6px;
        border-radius: 5px;
        background: #f1f5fb;
        color: #334155;
        font-size: 10px;
        line-height: 1.3;
    }

    /* SERVICE BAR */

    .service-bar {
        display: grid;
        grid-template-columns: repeat(4, minmax(0, 1fr));

        gap: 12px;
        padding: 17px 10px;

        background: rgba(22, 40, 75, 0.72);

        border: 1px solid rgba(130, 170, 255, 0.20);
        border-radius: 16px;

        backdrop-filter: blur(14px);
        -webkit-backdrop-filter: blur(14px);

        box-shadow: 0 8px 25px rgba(0, 0, 0, 0.12);
    }

    .service-item {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 13px;

        padding: 4px 15px;

        border-right: 1px solid rgba(255, 255, 255, 0.10);
    }

    .service-item:last-child {
        border-right: none;
    }

    .service-icon {
        display: flex;
        align-items: center;
        justify-content: center;

        flex-shrink: 0;

        width: 44px;
        height: 44px;

        background: rgba(69, 131, 255, 0.16);
        color: #80b4ff;

        border-radius: 50%;

        font-size: 21px;
    }

    .service-title {
        font-size: 14px;
        font-weight: 750;

        color: #ffffff;

        margin-bottom: 3px;
    }

    .service-description {
        font-size: 12px;
        color: #a8bad6;
        margin: 0;
    }

    /* EMPTY PRODUCT LIST */

    .product-empty {
        padding: 45px 20px;

        background: rgba(22, 40, 75, 0.72);
        border: 1px solid rgba(130, 170, 255, 0.20);
        border-radius: 16px;

        color: #ffffff;
        text-align: center;
    }

    .product-empty p {
        color: #abbcda;
        margin: 0;
    }

    /* ACCESSIBILITY */

    .category-card:focus-visible,
    .product-card:focus-visible,
    .section-link:focus-visible {
        outline: 3px solid #80b4ff;
        outline-offset: 4px;
    }

    /* RESPONSIVE */

    @media (max-width: 1199px) {

        .category-grid {
            grid-template-columns: repeat(3, minmax(0, 1fr));
        }

        .category-card {
            min-height: 145px;
        }

        .product-image {
            height: 195px;
        }

        .service-bar {
            grid-template-columns: repeat(2, minmax(0, 1fr));
        }

        .service-item {
            justify-content: flex-start;
        }

        .service-item:nth-child(2n) {
            border-right: none;
        }
    }

    @media (max-width: 767px) {

        .home-page {
            padding: 22px 0 30px;
            background-attachment: scroll;
        }

        .home-intro {
            align-items: flex-start;
            flex-direction: column;

            gap: 12px;

            margin-bottom: 20px;
            padding-bottom: 8px;
        }

        .home-title {
            font-size: 28px;
        }

        .home-subtitle {
            font-size: 13px;
        }

        .home-section {
            margin-bottom: 26px;
        }

        .section-title {
            font-size: 21px;
        }

        .section-link {
            font-size: 12px;
            padding: 7px 10px;
        }

        .category-grid {
            grid-template-columns: repeat(2, minmax(0, 1fr));
            gap: 10px;
        }

        .category-card {
            min-height: 125px;
            padding: 12px;
        }

        .category-name {
            font-size: 14px;
        }

        .category-arrow {
            width: 30px;
            height: 30px;
        }

        .product-image {
            height: 160px;
        }

        .product-card {
            padding: 8px;
            border-radius: 12px;
        }

        .product-info {
            padding: 10px 3px 5px;
        }

        .product-name {
            font-size: 14px;
        }

        .service-item {
            gap: 8px;
            padding: 5px;
            border: none;
        }

        .service-icon {
            width: 33px;
            height: 33px;
            font-size: 16px;
        }

        .service-title {
            font-size: 12px;
        }

        .service-description {
            font-size: 11px;
        }
    }

    @media (prefers-reduced-motion: reduce) {

        .category-card,
        .category-card::before,
        .category-arrow,
        .product-card,
        .product-image img,
        .section-link {
            transition: none;
        }
    }

</style>

<div class="home-page">

    <div class="container">

        <c:if test="${not empty sessionScope.toastMessage}">

            <div class="alert alert-danger alert-dismissible fade show mb-3"
                 role="alert">

                ${sessionScope.toastMessage}

                <button type="button"
                        class="btn-close"
                        data-bs-dismiss="alert">
                </button>

            </div>

            <c:remove var="toastMessage" scope="session"/>
            <c:remove var="toastType" scope="session"/>

        </c:if>

        <div class="home-intro">

            <div>

                <h1 class="home-title">
                    Khám phá sản phẩm
                </h1>

                <p class="home-subtitle">
                    Điện thoại, laptop và thiết bị công nghệ
                </p>

            </div>

        </div>

        <section class="home-section">

            <div class="section-header">

                <h2 class="section-title">
                    Danh mục sản phẩm
                </h2>

            </div>

            <div class="category-grid">

                <a href="${pageContext.request.contextPath}/shop?categoryId=4"
                   class="category-card category-phone">

                    <div class="category-content">

                        <div class="category-name">
                            Điện thoại
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

                <a href="${pageContext.request.contextPath}/shop?categoryId=2"
                   class="category-card category-laptop">

                    <div class="category-content">

                        <div class="category-name">
                            Laptop
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

                <a href="${pageContext.request.contextPath}/shop?categoryId=3"
                   class="category-card category-accessory">

                    <div class="category-content">

                        <div class="category-name">
                            Phụ kiện
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

                <a href="${pageContext.request.contextPath}/shop?categoryId=14"
                   class="category-card category-watch">

                    <div class="category-content">

                        <div class="category-name">
                            Đồng hồ<br>thông minh
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

                <a href="${pageContext.request.contextPath}/shop?categoryId=5"
                   class="category-card category-headphone">

                    <div class="category-content">

                        <div class="category-name">
                            Tai nghe
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

                <a href="${pageContext.request.contextPath}/shop?categoryId=15"
                   class="category-card category-camera">

                    <div class="category-content">

                        <div class="category-name">
                            Máy ảnh
                        </div>

                        <div class="category-arrow">
                            <i class="bi bi-arrow-right"></i>
                        </div>

                    </div>

                </a>

            </div>

        </section>

        <section class="home-section" id="recommended-products">

            <div class="section-header">

                <h2 class="section-title">
                    Sản phẩm nổi bật
                </h2>

                <a href="${pageContext.request.contextPath}/shop"
                   class="section-link">

                    Xem tất cả
                    <i class="bi bi-arrow-right"></i>

                </a>

            </div>

            <div class="row g-3">

                <c:choose>

                    <c:when test="${not empty productList}">

                        <c:forEach var="product"
                                   items="${productList}"
                                   begin="0"
                                   end="7">

                            <c:if test="${product.visibleInShop}">

                                <c:set var="featuredSku" value="${empty product.skus ? null : product.skus[0]}"/>
                                <c:url var="featuredProductUrl" value="/shop">
                                    <c:param name="action" value="detail"/>
                                    <c:param name="id" value="${product.productId}"/>
                                    <c:if test="${not empty featuredSku}">
                                        <c:param name="variantId" value="${featuredSku.variantId}"/>
                                    </c:if>
                                </c:url>

                                <div class="col-6 col-md-4 col-lg-3">

                                    <a href="${fn:escapeXml(featuredProductUrl)}"
                                       class="product-card">

                                        <div class="product-image">

                                            <c:choose>

                                                <c:when test="${not empty product.imageUrl}">

                                                    <img src="${pageContext.request.contextPath}/${fn:escapeXml(product.imageUrl)}"
                                                         alt="<c:out value='${product.productName}'/>"
                                                         loading="lazy">

                                                </c:when>

                                                <c:otherwise>

                                                    <i class="bi bi-box-seam"></i>

                                                </c:otherwise>

                                            </c:choose>

                                        </div>

                                        <div class="product-info">

                                            <div class="product-brand">

                                                <c:out value="${product.brand.brandName}"/>

                                                <c:if test="${product.discontinued}">

                                                    <span class="badge bg-secondary">
                                                        Ngừng kinh doanh
                                                    </span>

                                                </c:if>

                                            </div>

                                            <div class="product-name">
                                                <c:out value="${product.productName}"/>
                                            </div>
                                            <c:if test="${not empty product.modelCode}">
                                                <div class="product-model">Mã model: <c:out value="${product.modelCode}"/></div>
                                            </c:if>
                                            <c:if test="${not empty featuredSku}">
                                                <div class="product-price">
                                                    <fmt:formatNumber value="${featuredSku.price}" type="number" groupingUsed="true" maxFractionDigits="0"/> đ
                                                </div>
                                                <c:if test="${not empty featuredSku.originalPrice and featuredSku.originalPrice gt featuredSku.price and featuredSku.originalPrice gt 0}">
                                                    <div class="product-discount">
                                                        <del><fmt:formatNumber value="${featuredSku.originalPrice}" type="number" groupingUsed="true" maxFractionDigits="0"/> đ</del>
                                                        <span>-<fmt:formatNumber value="${(featuredSku.originalPrice - featuredSku.price) * 100 / featuredSku.originalPrice}" maxFractionDigits="0"/>%</span>
                                                    </div>
                                                </c:if>
                                                <c:if test="${not empty featuredSku.attributeValues}">
                                                    <div class="product-config">
                                                        <div class="product-config-label">Cấu hình</div>
                                                        <div class="product-config-list">
                                                            <c:forEach var="attribute" items="${featuredSku.attributeValues}" begin="0" end="3">
                                                                <c:if test="${not empty attribute.displayValue}">
                                                                    <span class="product-config-item"><c:out value="${attribute.attributeName}"/>: <c:out value="${attribute.displayValue}"/></span>
                                                                </c:if>
                                                            </c:forEach>
                                                        </div>
                                                    </div>
                                                </c:if>
                                            </c:if>
                                            <div class="product-rating">
                                                <c:choose>
                                                    <c:when test="${product.reviewCount gt 0}">
                                                        <span aria-hidden="true">★</span>
                                                        <fmt:formatNumber value="${product.averageRating}" minFractionDigits="1" maxFractionDigits="1"/>
                                                        (<c:out value="${product.reviewCount}"/> đánh giá)
                                                    </c:when>
                                                    <c:otherwise>Chưa có đánh giá</c:otherwise>
                                                </c:choose>
                                            </div>
                                            <c:if test="${product.soldQuantity gt 0}">
                                                <div class="product-sold">Đã bán <c:out value="${product.soldQuantity}"/></div>
                                            </c:if>
                                        </div>
                                    </a>
                                </div>

                            </c:if>

                        </c:forEach>

                    </c:when>

                    <c:otherwise>

                        <div class="col-12">

                            <div class="product-empty">

                                <i class="bi bi-box-seam fs-1 d-block mb-3"></i>

                                <h5>Chưa có sản phẩm</h5>

                                <p>
                                    Hiện tại OECS chưa có sản phẩm để hiển thị.
                                </p>

                            </div>

                        </div>

                    </c:otherwise>

                </c:choose>

            </div>

        </section>

        <section class="service-bar">

            <div class="service-item">

                <div class="service-icon">
                    <i class="bi bi-truck"></i>
                </div>

                <div>

                    <div class="service-title">
                        Giao hàng nhanh
                    </div>

                    <p class="service-description">
                        Toàn quốc, đúng hẹn
                    </p>

                </div>

            </div>

            <div class="service-item">

                <div class="service-icon">
                    <i class="bi bi-shield-check"></i>
                </div>

                <div>

                    <div class="service-title">
                        Sản phẩm chính hãng
                    </div>

                    <p class="service-description">
                        100% chính hãng
                    </p>

                </div>

            </div>

            <div class="service-item">

                <div class="service-icon">
                    <i class="bi bi-headset"></i>
                </div>

                <div>

                    <div class="service-title">
                        Hỗ trợ 24/7
                    </div>

                    <p class="service-description">
                        Luôn sẵn sàng
                    </p>

                </div>

            </div>

            <div class="service-item">

                <div class="service-icon">
                    <i class="bi bi-patch-check"></i>
                </div>

                <div>

                    <div class="service-title">
                        Bảo hành uy tín
                    </div>

                    <p class="service-description">
                        Đồng hành cùng bạn
                    </p>

                </div>

            </div>

        </section>

    </div>

</div>

<%@include file="/WEB-INF/include/order-footer.jspf"%>
