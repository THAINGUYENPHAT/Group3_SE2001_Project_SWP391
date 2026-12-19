<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<style>

    .detail-page {
        background: #fff;
        min-height: 100vh;
        padding: 30px 0 60px;
    }

    .detail-breadcrumb {
        font-size: 14px;
    }

    .detail-breadcrumb a {
        color: #667085;
        text-decoration: none;
    }

    .detail-breadcrumb a:hover {
        color: #0d6efd;
    }

    .detail-gallery {
        position: sticky;
        top: 100px;
    }

    .gallery-main {
        position: relative;
        width: 100%;
        aspect-ratio: 1 / 1;
        background: #f8fafc;
        border: 1px solid #edf0f4;
        border-radius: 18px;
        display: flex;
        align-items: center;
        justify-content: center;
        overflow: hidden;
    }

    .gallery-main img {
        width: 100%;
        height: 100%;
        object-fit: contain;
        padding: 16px;
        cursor: zoom-in;
    }

    .gallery-placeholder-icon {
        font-size: 90px;
        color: #cbd5e1;
    }

    .gallery-count {
        position: absolute;
        bottom: 14px;
        right: 14px;
        background: rgba(15, 23, 42, .75);
        color: #fff;
        border-radius: 30px;
        font-size: 12px;
        padding: 5px 12px;
    }

    .gallery-thumbnails {
        display: flex;
        gap: 10px;
        overflow-x: auto;
        padding: 12px 2px;
    }

    .gallery-thumb-button {
        width: 78px;
        height: 78px;
        flex-shrink: 0;
        border: 2px solid #e5e7eb;
        background: #fff;
        border-radius: 12px;
        padding: 5px;
        cursor: pointer;
    }

    .gallery-thumb-button:hover,
    .gallery-thumb-button.active {
        border-color: #0d6efd;
    }

    .gallery-thumb-button img {
        width: 100%;
        height: 100%;
        object-fit: contain;
    }

    .gallery-nav {
        position: absolute;
        top: 50%;
        transform: translateY(-50%);
        width: 42px;
        height: 42px;
        border: 1px solid #e2e8f0;
        border-radius: 50%;
        background: #fff;
        color: #334155;
        display: flex;
        align-items: center;
        justify-content: center;
        cursor: pointer;
        z-index: 5;
        box-shadow: 0 2px 10px rgba(0, 0, 0, .1);
    }

    .gallery-nav:hover {
        background: #0d6efd;
        color: #fff;
    }

    .gallery-prev {
        left: 10px;
    }

    .gallery-next {
        right: 10px;
    }

    .detail-page [hidden],
    .product-lightbox [hidden] {
        display: none !important;
    }

    .product-title {
        font-size: clamp(24px, 3vw, 32px);
        font-weight: 800;
        color: #142b4a;
        line-height: 1.3;
    }

    .product-variant-title {
        display: block;
        margin-top: 3px;
        font-size: .78em;
        font-weight: 600;
        color: #475569;
    }

    .product-subtitle {
        color: #667085;
        font-size: 14px;
    }

    .product-price-panel {
        background: #f8fafc;
        border: 1px solid #e8edf4;
        border-radius: 16px;
        padding: 24px;
    }

    .product-price-display {
        font-size: clamp(28px, 3.5vw, 38px);
        font-weight: 800;
        color: #e53935;
    }

    .product-original-price {
        font-size: 17px;
        color: #94a3b8;
        text-decoration: line-through;
    }

    .product-discount {
        color: #dc2626;
        background: #fee2e2;
        border-radius: 6px;
        padding: 4px 8px;
        font-size: 12px;
        font-weight: 700;
    }

    .variant-radio {
        position: absolute;
        opacity: 0;
        width: 1px;
        height: 1px;
    }

    .variant-label {
        display: block;
        width: 100%;
        min-height: 88px;
        padding: 13px;
        border: 2px solid #e5e7eb;
        border-radius: 12px;
        cursor: pointer;
        background: #fff;
    }

    .variant-radio:checked + .variant-label {
        border-color: #0d6efd;
        background: #eff6ff;
    }

    .variant-radio:focus-visible + .variant-label {
        outline: 3px solid #93c5fd;
        outline-offset: 2px;
    }

    .variant-radio:disabled + .variant-label {
        opacity: .5;
        cursor: not-allowed;
        background: #f8fafc;
    }

    .variant-label-name {
        display: block;
        font-size: 14px;
        font-weight: 700;
        color: #1e293b;
        overflow-wrap: anywhere;
    }

    .variant-label-price {
        display: block;
        margin-top: 5px;
        font-size: 13px;
        font-weight: 600;
        color: #dc2626;
    }

    .variant-label-stock {
        display: block;
        font-size: 12px;
        color: #64748b;
        margin-top: 4px;
    }

    .variant-selector {
        display: flex;
        flex-direction: column;
        gap: 18px;
    }

    .variant-group {
        display: grid;
        grid-template-columns: 126px minmax(0, 1fr);
        gap: 12px;
        align-items: start;
    }

    .variant-group-title {
        font-size: 14px;
        font-weight: 650;
        color: #475569;
        padding-top: 10px;
    }

    .variant-options {
        display: flex;
        flex-wrap: wrap;
        gap: 10px;
    }

    .variant-option {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: 8px;
        min-height: 45px;
        padding: 10px 15px;
        border: 1.5px solid #d1d5db;
        background: #fff;
        color: #172033;
        border-radius: 10px;
        font-size: 14px;
        font-weight: 650;
        cursor: pointer;
    }

    .variant-option:hover:not(:disabled) {
        border-color: #93c5fd;
        background: #f8fbff;
    }

    .variant-option[aria-pressed="true"] {
        border-color: #2563eb;
        background: #eff6ff;
        color: #1d4ed8;
        box-shadow: inset 0 0 0 1px #2563eb;
    }

    .variant-option:disabled {
        opacity: .45;
        cursor: not-allowed;
        text-decoration: line-through;
    }

    .variant-color-thumb {
        width: 34px;
        height: 34px;
        object-fit: contain;
        border-radius: 6px;
        background: #fff;
    }

    .variant-selection-summary {
        color: #64748b;
        font-size: 13px;
        line-height: 1.6;
    }

    .purchase-button {
        min-height: 54px;
        border-radius: 12px;
        font-size: 16px;
        font-weight: 700;
    }

    .detail-section-title {
        font-size: 24px;
        font-weight: 800;
        color: #142b4a;
        padding-bottom: 16px;
        border-bottom: 1px solid #edf0f4;
        margin-bottom: 24px;
    }

    .description-container {
        position: relative;
    }

    .product-description-content {
        white-space: normal;
        line-height: 1.9;
        color: #334155;
        overflow: hidden;
    }

    .product-description-content.collapsed {
        max-height: 250px;
    }

    .product-description-content img {
        display: block;
        max-width: 100%;
        max-height: 420px;
        object-fit: contain;
        margin: 20px auto;
        border-radius: 14px;
    }

    .description-overlay {
        position: absolute;
        bottom: 0;
        left: 0;
        right: 0;
        height: 100px;
        background: linear-gradient(
            to bottom,
            rgba(255, 255, 255, 0),
            #fff
            );
        pointer-events: none;
    }

    .review-card {
        border: 1px solid #e9edf3;
        border-radius: 14px;
        padding: 22px;
        margin-bottom: 16px;
    }

    .review-image {
        width: 90px;
        height: 90px;
        object-fit: cover;
        border-radius: 8px;
        border: 1px solid #dee2e6;
    }

    .related-card {
        display: flex;
        flex-direction: column;
        height: 100%;
        border: 1px solid #e5e7eb;
        border-radius: 14px;
        padding: 16px;
        text-decoration: none;
        color: #1e293b;
        transition: box-shadow .2s;
    }

    .related-card:hover {
        box-shadow: 0 6px 20px rgba(0, 0, 0, .08);
    }

    .related-image {
        width: 100%;
        aspect-ratio: 1 / 1;
        object-fit: contain;
    }

    .related-card-name {
        font-size: 15px;
        font-weight: 700;
        line-height: 1.5;
        margin: 8px 0;
    }

    .product-lightbox {
        width: min(94vw, 1100px);
        max-width: none;
        max-height: 95vh;
        margin: auto;
        padding: 16px;
        border: none;
        border-radius: 18px;
        background: #fff;
    }

    .product-lightbox::backdrop {
        background: rgba(0, 0, 0, .85);
    }

    .lightbox-stage {
        position: relative;
        width: 100%;
        height: min(75vh, 750px);
    }

    .lightbox-stage img {
        width: 100%;
        height: 100%;
        object-fit: contain;
    }

    @media (max-width: 991.98px) {

        .detail-gallery {
            position: static;
        }
    }

    @media (max-width: 575.98px) {

        .variant-group {
            grid-template-columns: 1fr;
        }

        .variant-group-title {
            padding-top: 0;
        }

        .gallery-thumb-button {
            width: 65px;
            height: 65px;
        }

        .product-price-panel {
            padding: 18px;
        }

        .gallery-nav {
            width: 34px;
            height: 34px;
        }

        .lightbox-stage {
            height: 65vh;
        }
    }


    /* BUY NOW - bottom sheet like the supplied mobile reference */
    .oe-buy-now-overlay[hidden] {
        display: none !important;
    }

    .oe-buy-now-overlay {
        position: fixed;
        inset: 0;
        z-index: 3000;
    }

    .oe-buy-now-backdrop {
        position: absolute;
        inset: 0;
        background: rgba(15, 23, 42, .66);
    }

    .oe-buy-now-sheet {
        position: absolute;
        bottom: 0;
        left: 50%;
        transform: translateX(-50%);
        width: min(100%, 630px);
        max-height: 90vh;
        max-height: 90dvh;
        display: flex;
        flex-direction: column;
        overflow: hidden;
        border-radius: 22px 22px 0 0;
        background: #fff;
        box-shadow: 0 -10px 45px rgba(15, 23, 42, .22);
        animation: oeBuyNowSlide .22s ease-out;
    }

    @keyframes oeBuyNowSlide {
        from {
            transform: translate(-50%, 35px);
            opacity: .7;
        }
        to   {
            transform: translate(-50%, 0);
            opacity: 1;
        }
    }

    body.oe-buy-now-open {
        overflow: hidden;
    }

    .oe-buy-now-sheet > form {
        display: flex;
        flex-direction: column;
        min-height: 0;
        max-height: 90vh;
        max-height: 90dvh;
    }

    .oe-buy-now-scroll {
        flex: 1 1 auto;
        min-height: 0;
        overflow-y: auto;
        overscroll-behavior: contain;
        padding: 22px 22px 16px;
    }

    .oe-buy-now-close {
        position: absolute;
        top: 12px;
        right: 12px;
        border: none;
        background: #fff;
        color: #64748b;
        width: 38px;
        height: 38px;
        border-radius: 50%;
        font-size: 23px;
        z-index: 1;
    }

    .oe-buy-now-head {
        display: flex;
        align-items: end;
        gap: 15px;
        padding-right: 30px;
        margin-bottom: 23px;
    }

    .oe-buy-now-image {
        flex: 0 0 114px;
        width: 114px;
        height: 114px;
        overflow: hidden;
        border-radius: 12px;
        background: #f8fafc;
        border: 1px solid #e2e8f0;
        display: flex;
        align-items: center;
        justify-content: center;
        color: #94a3b8;
    }

    .oe-buy-now-image img {
        width: 100%;
        height: 100%;
        object-fit: contain;
    }
    .oe-buy-now-image img[hidden],
    .oe-buy-now-image i[hidden] {
        display: none !important;
    }

    .oe-buy-now-product {
        font-size: 13px;
        color: #475569;
        line-height: 1.5;
    }
    .oe-buy-now-price {
        color: #ee4d2d;
        font-size: 27px;
        font-weight: 750;
    }
    .oe-buy-now-original {
        color: #94a3b8;
        font-size: 13px;
        text-decoration: line-through;
    }
    .oe-buy-now-stock {
        color: #64748b;
        font-size: 13px;
        margin-top: 6px;
    }
    .oe-buy-now-section {
        padding: 20px 0;
        border-top: 1px solid #edf2f7;
    }
    .oe-buy-now-label {
        margin: 0 0 12px;
        font-size: 15px;
        font-weight: 700;
    }
    .oe-buy-now-variants {
        display: flex;
        flex-wrap: wrap;
        gap: 9px;
    }
    .oe-buy-now-variant {
        min-height: 42px;
        border-radius: 8px;
        padding: 8px 14px;
        border: 1px solid #d7dce4;
        background: #f8fafc;
        color: #334155;
        font-size: 14px;
        cursor: pointer;
        text-align: left;
    }
    .oe-buy-now-variant[aria-pressed="true"] {
        color: #ee4d2d;
        background: #fff7f3;
        border-color: #ee4d2d;
        box-shadow: inset 0 0 0 1px #ee4d2d;
    }
    .oe-buy-now-variant:disabled {
        opacity: .45;
        cursor: not-allowed;
    }
    .oe-buy-now-quantity-row {
        display: flex;
        justify-content: space-between;
        align-items: center;
        gap: 12px;
    }
    .oe-buy-now-quantity {
        display: flex;
        align-items: center;
    }
    .oe-buy-now-quantity button,
    .oe-buy-now-quantity input {
        height: 40px;
        width: 44px;
        border: 1px solid #d5dae3;
        background: #fff;
        text-align: center;
    }
    .oe-buy-now-quantity button {
        font-size: 21px;
    }
    .oe-buy-now-quantity button:first-child {
        border-radius: 7px 0 0 7px;
    }
    .oe-buy-now-quantity button:last-child {
        border-radius: 0 7px 7px 0;
    }
    .oe-buy-now-quantity input {
        width: 60px;
        border-left: 0;
        border-right: 0;
        border-radius: 0;
        -moz-appearance: textfield;
    }
    .oe-buy-now-quantity input::-webkit-inner-spin-button,
    .oe-buy-now-quantity input::-webkit-outer-spin-button {
        -webkit-appearance: none;
        margin: 0;
    }
    .oe-buy-now-footer {
        flex: 0 0 auto;
        background: #fff;
        border-top: 1px solid #e2e8f0;
        padding: 13px 22px max(13px, env(safe-area-inset-bottom));
    }
    .oe-buy-now-submit {
        width: 100%;
        min-height: 51px;
        border: 0;
        border-radius: 9px;
        color: #fff;
        font-size: 17px;
        font-weight: 700;
        background: #ee4d2d;
    }
    .oe-buy-now-submit:disabled {
        opacity: .45;
        cursor: not-allowed;
    }
    .oe-buy-now-total {
        display: flex;
        justify-content: space-between;
        gap: 10px;
        margin-bottom: 11px;
        font-size: 13px;
    }
    .oe-buy-now-total strong {
        font-size: 19px;
        color: #ee4d2d;
    }

    @media (max-width: 575.98px) {
        .oe-buy-now-scroll {
            padding: 17px 17px 12px;
        }
        .oe-buy-now-head {
            gap: 12px;
        }
        .oe-buy-now-image {
            flex-basis: 104px;
            width: 104px;
            height: 104px;
        }
        .oe-buy-now-footer {
            padding-left: 14px;
            padding-right: 14px;
        }
        .oe-buy-now-price {
            font-size: 23px;
        }
    }

</style>

<div class="detail-page"
     id="productDetailPage" data-discontinued="${product.discontinued}"
     data-context-path="<c:out value='${pageContext.request.contextPath}'/>"
     data-selected-variant="${selectedVariantId}">

    <div class="container">

        <%-- =========================================
             1. BREADCRUMB
             ========================================= --%>

        <nav aria-label="breadcrumb"
             class="detail-breadcrumb mb-4">

            <ol class="breadcrumb">

                <li class="breadcrumb-item">

                    <a href="${pageContext.request.contextPath}/shop">
                        Sản phẩm
                    </a>

                </li>

                <li class="breadcrumb-item">

                    <a href="${pageContext.request.contextPath}/shop?categoryId=${product.categoryId}">

                        <c:out value="${product.category.categoryName}"/>

                    </a>

                </li>

                <li id="productBreadcrumbName" class="breadcrumb-item active"
                    aria-current="page">

                    <c:out value="${product.productName}"/>

                </li>

            </ol>

        </nav>

        <div class="row g-4 g-lg-5 mb-5">

            <%-- =====================================
                 2. PRODUCT GALLERY
                 ===================================== --%>

            <div class="col-lg-5">

                <div class="detail-gallery">

                    <div class="gallery-main mb-2">

                        <c:choose>
                            <c:when test="${not empty initialImageUrl}">
                                <img id="mainProductImage"
                                     src="${fn:escapeXml(initialImageUrl)}"
                                     alt="${fn:escapeXml(product.productName)}"
                                     fetchpriority="high" decoding="async"
                                     role="button" tabindex="0" aria-haspopup="dialog">
                            </c:when>
                            <c:otherwise>
                        <img id="mainProductImage"
                             alt="Ảnh sản phẩm"
                             role="button"
                             tabindex="0"
                             aria-label="Phóng to ảnh sản phẩm"
                             aria-haspopup="dialog"
                             hidden>
                            </c:otherwise>
                        </c:choose>

                        <i id="galleryPlaceholder"
                           class="bi bi-image gallery-placeholder-icon">
                        </i>

                        <button type="button"
                                id="galleryPrev"
                                class="gallery-nav gallery-prev"
                                aria-label="Ảnh trước"
                                hidden>

                            <i class="bi bi-chevron-left"></i>

                        </button>

                        <button type="button"
                                id="galleryNext"
                                class="gallery-nav gallery-next"
                                aria-label="Ảnh tiếp theo"
                                hidden>

                            <i class="bi bi-chevron-right"></i>

                        </button>

                        <span id="galleryCount"
                              class="gallery-count"
                              hidden>
                        </span>

                    </div>

                    <div id="galleryThumbnails"
                         class="gallery-thumbnails"
                         aria-label="Danh sách ảnh sản phẩm">
                    </div>

                    <p id="gallerySourceLabel"
                       class="small text-muted mb-0">
                    </p>

                </div>

            </div>

            <%-- =====================================
                 3. THÔNG TIN SẢN PHẨM
                 ===================================== --%>

            <div class="col-lg-7">

                <div class="mb-3">

                    <span class="badge bg-primary-subtle
                          text-primary rounded-pill px-3 py-2">

                        <i class="bi bi-patch-check-fill me-1"></i>

                        <c:out value="${product.brand.brandName}"/>

                    </span>

                    <c:if test="${not empty product.modelCode}">

                        <span class="badge bg-light
                              text-secondary border
                              rounded-pill px-3 py-2 ms-1">

                            Model:

                            <c:out value="${product.modelCode}"/>

                        </span>

                    </c:if>

                </div>

                <h1 id="productTitle" class="product-title mb-3">
                    <span id="productTitleBase"><c:out value="${product.productName}"/></span>
                    <span id="productVariantTitle" class="product-variant-title" hidden></span>
                </h1>

                <div class="d-flex flex-wrap align-items-center
                     gap-3 product-subtitle mb-4">

                    <span>

                        <i class="bi bi-tag me-1"></i>

                        <c:out value="${product.category.categoryName}"/>

                    </span>

                    <span>

                        <i class="bi bi-star-fill
                           text-warning me-1"></i>

                        <c:choose>

                            <c:when test="${totalReviews > 0}">

                                <strong>

                                    <fmt:formatNumber
                                        value="${averageRating}"
                                        minFractionDigits="1"
                                        maxFractionDigits="1"/>

                                </strong>

                                (${totalReviews} đánh giá)

                            </c:when>

                            <c:otherwise>

                                Chưa có đánh giá

                            </c:otherwise>

                        </c:choose>

                    </span>

                    <span>

                        <i class="bi bi-bag-check me-1"></i>

                        <fmt:formatNumber
                            value="${purchaseCount}"
                            pattern="#,##0"/>

                        lượt mua

                    </span>

                </div>

                <%-- =================================
                     4. GIÁ VÀ TỒN KHO
                     ================================= --%>

                <div class="product-price-panel mb-4">

                    <div class="small text-muted mb-2">

                        Giá bán

                    </div>

                    <div id="displayPrice"
                         class="product-price-display">

                        <c:choose>

                            <c:when test="${product.discontinued}">Ngừng kinh doanh</c:when>
                            <c:when test="${empty selectedVariant}">

                                Liên hệ

                            </c:when>

                            <c:when test="${not selectedVariant.active}">

                                Ngừng kinh doanh

                            </c:when>

                            <c:otherwise>

                                <fmt:formatNumber
                                    value="${selectedVariant.price}"
                                    pattern="#,##0"/>

                                ₫

                            </c:otherwise>

                        </c:choose>

                    </div>

                    <div class="d-flex flex-wrap
                         align-items-center gap-2 mt-2">

                        <span id="displayOriginalPrice"
                              class="product-original-price"
                              hidden>
                        </span>

                        <span id="displayDiscount"
                              class="product-discount"
                              hidden>
                        </span>

                    </div>

                    <div id="displayStock" role="status" aria-live="polite"
                         class="mt-3 fw-medium">

                        <c:choose>

                            <c:when test="${product.discontinued}">
                                <span class="text-secondary">Sản phẩm này đã ngừng kinh doanh.</span>
                            </c:when>
                            <c:when test="${empty variants}">

                                <span class="text-muted">

                                    Chưa có phiên bản kinh doanh

                                </span>

                            </c:when>

                            <c:when test="${not selectedVariant.active}">

                                <span class="text-secondary">

                                    Phiên bản này đã ngừng kinh doanh

                                </span>

                            </c:when>

                            <c:when test="${selectedVariant.availableQuantity > 0}">

                                <span class="text-success">

                                    Còn ${selectedVariant.availableQuantity}
                                    sản phẩm

                                </span>

                            </c:when>

                            <c:otherwise>

                                <span class="text-danger">

                                    Hết hàng

                                </span>

                            </c:otherwise>

                        </c:choose>

                    </div>

                </div>

                <%-- =================================
                     5. CHỌN PRODUCT VARIANT
                     ================================= --%>

                <c:choose>

                    <c:when test="${not empty variants}">

                        <div class="d-flex justify-content-between
                             align-items-center gap-2 mb-3">

                            <h5 class="fw-bold mb-0">

                                Chọn phiên bản

                            </h5>

                            <small class="text-muted">

                                ${fn:length(variants)} phiên bản

                            </small>

                        </div>

                        <div id="variantGroups"
                             class="variant-selector mb-3"
                             aria-label="Chọn cấu hình và màu sắc"
                             hidden>
                        </div>

                        <p id="variantSelectionSummary"
                           class="variant-selection-summary"
                           aria-live="polite"
                           hidden>
                        </p>

                        <p id="variantNotice"
                           class="small text-primary"
                           role="status"
                           hidden>
                        </p>

                        <%-- Danh sách phiên bản dự phòng --%>

                        <div id="variantFallback"
                             class="row g-2 mb-4">

                            <c:forEach items="${variants}"
                                       var="variant">

                                <div class="col-6 col-md-4">

                                    <input type="radio"
                                           name="variantId"
                                           id="variant_${variant.variantId}"
                                           value="${variant.variantId}"
                                           class="variant-radio"

                                           data-price="${variant.price}"

                                           data-original-price="${variant.originalPrice}"

                                           data-stock="${variant.availableQuantity}"

                                           data-active="${product.sellable and variant.active}"

                                           ${variant.variantId eq selectedVariantId ? 'checked' : ''}>

                                    <label class="variant-label"
                                           for="variant_${variant.variantId}">

                                        <span class="variant-label-name">

                                            <c:choose>

                                                <c:when test="${not empty variant.attributeValues}">

                                                    <c:forEach
                                                        items="${variant.attributeValues}"
                                                        var="attr"
                                                        varStatus="st">

                                                        <c:if test="${not st.first}">
                                                            ·
                                                        </c:if>

                                                        <c:out value="${attr.displayValue}"/>

                                                    </c:forEach>

                                                </c:when>

                                                <c:otherwise>

                                                    Phiên bản
                                                    #${variant.variantId}

                                                </c:otherwise>

                                            </c:choose>

                                        </span>

                                        <span class="variant-label-price">

                                            <c:choose>

                                                <c:when test="${product.discontinued or not variant.active}">

                                                    Ngừng kinh doanh

                                                </c:when>

                                                <c:otherwise>

                                                    <fmt:formatNumber
                                                        value="${variant.price}"
                                                        pattern="#,##0"/>

                                                    ₫

                                                </c:otherwise>

                                            </c:choose>

                                        </span>

                                        <span class="variant-label-stock">

                                            <c:choose>

                                                <c:when test="${product.discontinued or not variant.active}">

                                                    Ngừng kinh doanh

                                                </c:when>

                                                <c:when test="${variant.availableQuantity > 0}">

                                                    Còn ${variant.availableQuantity}

                                                </c:when>

                                                <c:otherwise>

                                                    Hết hàng

                                                </c:otherwise>

                                            </c:choose>

                                        </span>

                                    </label>

                                </div>

                            </c:forEach>

                        </div>

                    </c:when>

                    <c:otherwise>

                        <div class="alert alert-warning">

                            Sản phẩm hiện chưa có
                            phiên bản để đặt mua.

                        </div>

                    </c:otherwise>

                </c:choose>

                <%-- =================================
                     6. ADD TO CART
                     ================================= --%>


                <section class="spec-featured" id="featuredSpecifications" ${empty featuredSpecs ? 'hidden' : ''}>
  <h3>Th&#244;ng s&#7889; n&#7893;i b&#7853;t</h3>
  <dl id="featuredSpecsContent">
    <c:forEach items="${featuredSpecs}" var="row">
      <div class="spec-row"><dt><c:out value="${row.name}"/></dt><dd><c:out value="${row.value}"/></dd></div>
    </c:forEach>
  </dl>
</section>

                <form id="addToCartForm"
                      method="post"
                      action="${pageContext.request.contextPath}/cart"
                      data-can-buy="${canBuyProduct and product.sellable and not empty sessionScope.loggedInUser and sessionScope.loggedInUser.customer}">

                    <input type="hidden"
                           name="productId"
                           value="${product.productId}">

                    <input type="hidden"
                           name="csrfToken"
                           value="${cartCsrfToken}">

                    <input type="hidden"
                           id="cartVariantId"
                           name="variantId"
                           value="${selectedVariantId}">


                    <!-- CHON SO LUONG -->
                    <input type="hidden" name="quantity" value="1">

                    <div class="row g-2 mt-4">

                        <!-- THEM VAO GIO HANG -->
                        <div class="col-6">

                            <button type="submit"
                                    name="action"
                                    value="add"
                                    class="btn btn-outline-primary btn-lg purchase-button w-100"
                                    id="btnAddToCart"
                                    disabled>

                                <i class="bi bi-cart-plus me-1"></i>

                                <span id="addToCartText">
                                    THÊM VÀO GIỎ
                                </span>

                            </button>

                        </div>

                        <!-- MUA NGAY -->
                        <div class="col-6">


                            <button type="button"
                                    class="btn btn-danger btn-lg purchase-button w-100"
                                    id="btnBuyNow"
                                    disabled>
                                <i class="bi bi-bag-check me-1"></i>
                                MUA NGAY
                            </button>


                        </div>

                    </div>

                </form>

                <%-- Thông báo sau khi thêm sản phẩm --%>
                <c:if test="${not empty sessionScope.cartAddMessage}">

                    <div id="cartAddFeedback"
                         class="alert mt-3 ${sessionScope.cartAddSuccess ? 'alert-success' : 'alert-danger'}"
                         role="status">

                        <c:out value="${sessionScope.cartAddMessage}"/>

                    </div>

                    <c:remove var="cartAddMessage" scope="session"/>
                    <c:remove var="cartAddSuccess" scope="session"/>

                </c:if>

                <c:if test="${empty sessionScope.loggedInUser}">

                    <div class="text-center text-warning mt-3 small">
                        <i class="bi bi-exclamation-circle me-1"></i>
                        Vui lòng đăng nhập để thêm sản phẩm vào giỏ hàng.
                    </div>

                </c:if>

                <div class="d-flex flex-wrap gap-3
                     text-muted small mt-4">

                    <span>

                        <i class="bi bi-shield-check me-1"></i>

                        Thông tin theo từng phiên bản

                    </span>

                    <span>

                        <i class="bi bi-images me-1"></i>

                        Hình ảnh thay đổi khi chọn phiên bản

                    </span>

                </div>

            </div>

        </div>

        <%-- =========================================
             7. THÔNG SỐ KỸ THUẬT
             ========================================= --%>

        <div class="row mt-5">

            <div class="col-12">

                <jsp:include page="/WEB-INF/shop/specifications.jsp"/>

            </div>

        </div>

        <%-- =========================================
             8. MÔ TẢ SẢN PHẨM
             ========================================= --%>

        <section class="row mt-5">

            <div class="col-lg-10 mx-auto">

                <h3 class="detail-section-title">

                    Mô tả sản phẩm

                </h3>

                <c:choose>

                    <c:when test="${not empty product.description}">

                        <div class="border rounded-4 p-4">

                            <div id="descContainer"
                                 class="description-container">

                                <div id="descContent"
                                     class="product-description-content">

                                    <c:out
                                        value="${productDescriptionHtml}"
                                        escapeXml="false"/>

                                </div>

                                <div id="descOverlay"
                                     class="description-overlay"
                                     hidden>
                                </div>

                            </div>

                            <div class="text-center mt-3">

                                <button type="button"
                                        id="btnToggleDesc"
                                        class="btn btn-outline-primary"
                                        aria-expanded="true"
                                        aria-controls="descContent"
                                        hidden>

                                    Xem thêm

                                </button>

                            </div>

                        </div>

                    </c:when>

                    <c:otherwise>

                        <p class="text-muted">

                            Sản phẩm chưa có mô tả chi tiết.

                        </p>

                    </c:otherwise>

                </c:choose>

            </div>

        </section>

        <%-- =========================================
             9. ĐÁNH GIÁ SẢN PHẨM
             ========================================= --%>

        <section class="row mt-5">

            <div class="col-lg-10 mx-auto">

                <h3 class="detail-section-title">

                    Đánh giá sản phẩm

                </h3>

                <div class="border rounded-4 p-4 mb-4">

                    <div class="row align-items-center">

                        <div class="col-md-4 text-center mb-3 mb-md-0">

                            <div class="display-4 fw-bold text-warning">

                                <fmt:formatNumber
                                    value="${averageRating}"
                                    minFractionDigits="1"
                                    maxFractionDigits="1"/>

                                <span class="fs-4 text-muted">
                                    /5
                                </span>

                            </div>

                            <div class="text-warning fs-4">

                                <c:forEach begin="1"
                                           end="5"
                                           var="star">

                                    <c:choose>

                                        <c:when test="${star le averageRating}">

                                            <i class="bi bi-star-fill"></i>

                                        </c:when>

                                        <c:otherwise>

                                            <i class="bi bi-star"></i>

                                        </c:otherwise>

                                    </c:choose>

                                </c:forEach>

                            </div>

                            <div class="text-muted">

                                ${totalReviews} đánh giá

                            </div>

                        </div>

                        <div class="col-md-8">

                            <c:forEach begin="1"
                                       end="5"
                                       var="index">

                                <c:set var="ratingLevel"
                                       value="${6 - index}"/>

                                <c:set var="ratingCount"
                                       value="${0}"/>

                                <c:forEach items="${reviews}"
                                           var="item">

                                    <c:if test="${item.rating eq ratingLevel}">

                                        <c:set var="ratingCount"
                                               value="${ratingCount + 1}"/>

                                    </c:if>

                                </c:forEach>

                                <c:set var="ratingPercent"
                                       value="${totalReviews gt 0 ? ratingCount * 100.0 / totalReviews : 0}"/>

                                <div class="d-flex align-items-center
                                     gap-2 mb-2">

                                    <span>

                                        ${ratingLevel}

                                        <i class="bi bi-star-fill
                                           text-warning"></i>

                                    </span>

                                    <div class="progress flex-grow-1"
                                         style="height: 8px;">

                                        <div class="progress-bar bg-warning"
                                             style="width: ${ratingPercent}%;"
                                             role="progressbar"
                                             aria-label="${ratingLevel} sao"
                                             aria-valuenow="${ratingPercent}"
                                             aria-valuemin="0"
                                             aria-valuemax="100">

                                        </div>

                                    </div>

                                    <small class="text-muted">

                                        ${ratingCount}

                                    </small>

                                </div>

                            </c:forEach>

                        </div>

                    </div>

                </div>

                <c:choose>

                    <c:when test="${not empty reviews}">

                        <c:forEach items="${reviews}"
                                   var="review">

                            <div class="review-card">

                                <div class="d-flex
                                     justify-content-between
                                     align-items-start
                                     flex-wrap gap-2 mb-3">

                                    <div>

                                        <div class="fw-bold mb-1">

                                            Khách hàng

                                        </div>

                                        <div class="text-warning">

                                            <c:forEach begin="1"
                                                       end="5"
                                                       var="star">

                                                <c:choose>

                                                    <c:when test="${star le review.rating}">

                                                        <i class="bi bi-star-fill"></i>

                                                    </c:when>

                                                    <c:otherwise>

                                                        <i class="bi bi-star"></i>

                                                    </c:otherwise>

                                                </c:choose>

                                            </c:forEach>

                                            <span class="text-muted ms-1">

                                                (${review.rating}/5)

                                            </span>

                                        </div>

                                    </div>

                                    <small class="text-muted">

                                        <fmt:formatDate
                                            value="${review.createdAt}"
                                            pattern="dd/MM/yyyy HH:mm"/>

                                    </small>

                                </div>

                                <p class="mb-3"
                                   style="white-space: pre-line;">

                                    <c:out value="${review.comment}"/>

                                </p>

                                <c:if test="${not empty review.images}">

                                    <div class="d-flex flex-wrap gap-2">

                                        <c:forEach items="${review.images}"
                                                   var="image">

                                            <img class="review-image"
                                                 data-resolve-image="<c:out value='${image}'/>"
                                                 alt="Ảnh đánh giá"
                                                 loading="lazy"
                                                 hidden>

                                        </c:forEach>

                                    </div>

                                </c:if>

                            </div>

                        </c:forEach>

                    </c:when>

                    <c:otherwise>

                        <div class="alert alert-light border">

                            Sản phẩm này chưa có đánh giá nào.

                        </div>

                    </c:otherwise>

                </c:choose>

            </div>

        </section>

        <%-- =========================================
             10. SẢN PHẨM TƯƠNG TỰ
             ========================================= --%>

        <c:if test="${not empty relatedProducts}">

            <section class="mt-5">

                <div class="d-flex justify-content-between
                     align-items-center mb-4">

                    <h2 class="fw-bold fs-4 mb-0">

                        Sản phẩm tương tự

                    </h2>

                    <c:url var="categoryUrl"
                           value="/shop">

                        <c:param name="categoryId"
                                 value="${product.categoryId}"/>

                    </c:url>

                    <a href="${fn:escapeXml(categoryUrl)}"
                       class="btn btn-outline-primary btn-sm">

                        Xem tất cả

                    </a>

                </div>

                <div class="row g-3">

                    <c:forEach items="${relatedProducts}"
                               var="related"
                               varStatus="st">

                        <c:if test="${st.index lt 8 and related.visibleInShop}">

                            <div class="col-6 col-md-4 col-lg-3">

                                <c:url var="relatedUrl"
                                       value="/shop">

                                    <c:param name="action"
                                             value="detail"/>

                                    <c:param name="id"
                                             value="${related.productId}"/>

                                </c:url>

                                <a class="related-card"
                                   href="${fn:escapeXml(relatedUrl)}">

                                    <div class="text-center mb-3">

                                        <c:choose>

                                            <c:when test="${not empty related.imageUrl}">

                                                <img class="related-image"
                                                     data-resolve-image="<c:out value='${related.imageUrl}'/>"
                                                     alt="<c:out value='${related.productName}'/>"
                                                     loading="lazy"
                                                     hidden>

                                            </c:when>

                                            <c:otherwise>

                                                <div class="related-image
                                                     d-flex
                                                     align-items-center
                                                     justify-content-center">

                                                    <i class="bi bi-image
                                                       fs-1 text-secondary">
                                                    </i>

                                                </div>

                                            </c:otherwise>

                                        </c:choose>

                                    </div>

                                    <small class="text-muted">

                                        <c:out value="${related.brand.brandName}"/>

                                    </small>

                                    <h3 class="related-card-name">

                                        <c:out value="${related.productName}"/>

                                    </h3>

                                    <div class="mt-auto fw-bold text-danger">

                                        <c:choose>

                                            <c:when test="${related.discontinued}"><span class="badge bg-secondary">Ngừng kinh doanh</span></c:when>
                                            <c:when test="${related.minPrice gt 0}">

                                                <fmt:formatNumber
                                                    value="${related.minPrice}"
                                                    pattern="#,##0"/>

                                                ₫

                                            </c:when>

                                            <c:otherwise>

                                                Liên hệ

                                            </c:otherwise>

                                        </c:choose>

                                    </div>

                                </a>

                            </div>

                        </c:if>

                    </c:forEach>

                </div>

            </section>

        </c:if>

    </div>

    <%-- =============================================
         11. LIGHTBOX
         ============================================= --%>

    <dialog id="productLightbox"
            class="product-lightbox"
            aria-label="Ảnh sản phẩm phóng to">

        <div class="d-flex justify-content-between
             align-items-center mb-3">

            <strong>

                Hình ảnh sản phẩm

            </strong>

            <button type="button"
                    id="lightboxClose"
                    class="btn-close"
                    aria-label="Đóng">
            </button>

        </div>

        <div class="lightbox-stage">

            <img id="lightboxImage"
                 alt="Ảnh sản phẩm">

            <button type="button"
                    id="lightboxPrev"
                    class="gallery-nav gallery-prev"
                    aria-label="Ảnh trước">

                <i class="bi bi-chevron-left"></i>

            </button>

            <button type="button"
                    id="lightboxNext"
                    class="gallery-nav gallery-next"
                    aria-label="Ảnh tiếp theo">

                <i class="bi bi-chevron-right"></i>

            </button>

        </div>

        <div id="lightboxCounter"
             class="text-center text-muted mt-3"
             aria-live="polite">
        </div>

    </dialog>

    <%-- =============================================
         12. DỮ LIỆU ẢNH CHUNG CỦA PRODUCT
         ============================================= --%>

    <div id="productGalleryData" hidden>

        <c:if test="${not empty product.imageUrl}">

            <span class="gallery-data-item"

                  data-url="<c:out value='${product.imageUrl}'/>"
                  data-display-url="<c:out value='${displayImages[product.imageUrl]}'/>"
                  data-thumb-url="<c:out value='${thumbnailImages[product.imageUrl]}'/>"

                  data-alt="<c:out value='${product.productName}'/>">

            </span>

        </c:if>

        <c:forEach items="${product.galleryImages}"
                   var="img">

            <span class="gallery-data-item"

                  data-url="<c:out value='${img.imageUrl}'/>"
                  data-display-url="<c:out value='${displayImages[img.imageUrl]}'/>"
                  data-thumb-url="<c:out value='${thumbnailImages[img.imageUrl]}'/>"

                  data-alt="<c:out value='${img.altText}'/>">

            </span>

        </c:forEach>

    </div>

    <%-- =============================================
         13. DỮ LIỆU ẢNH RIÊNG CỦA VARIANT
         ============================================= --%>

    <div id="variantGalleryData" hidden>

        <c:forEach items="${variants}"
                   var="variant">

            <div class="variant-gallery-record"
                 data-variant-id="${variant.variantId}">

                <c:forEach
                    items="${variantImagesByVariantId[variant.variantId]}"
                    var="img">

                    <span class="gallery-data-item"

                          data-url="<c:out value='${img.imageUrl}'/>"
                          data-display-url="<c:out value='${displayImages[img.imageUrl]}'/>"
                          data-thumb-url="<c:out value='${thumbnailImages[img.imageUrl]}'/>"

                          data-alt="<c:out value='${img.altText}'/>">

                    </span>

                </c:forEach>

            </div>

        </c:forEach>

    </div>

    <%-- =============================================
         14. DỮ LIỆU THUỘC TÍNH VARIANT
         ============================================= --%>

    <div id="variantData" hidden>

        <c:forEach items="${variants}"
                   var="variant">

            <div class="variant-record"
                 data-variant-id="${variant.variantId}">

                <c:forEach
                    items="${variant.attributeValues}"
                    var="attr">

                    <span class="variant-attribute-record"

                          data-attribute-id="${attr.attributeId}"
                          data-spec-group="<c:out value='${specDefinitions[attr.attributeId].group}'/>"
                          data-spec-order="${specDefinitions[attr.attributeId].order}"
                          data-spec-rank="${specDefinitions[attr.attributeId].rank}"

                          data-name="<c:out value='${attr.attributeName}'/>"

                          data-value="<c:out value='${attr.displayValue}'/>">

                    </span>

                </c:forEach>

            </div>

        </c:forEach>

    </div>

</div>

<%-- =====================================================
     BUY NOW BOTTOM SHEET - HTML form POST, no AJAX
     Outside the addToCartForm to avoid nested forms.
     ===================================================== --%>
<div id="buyNowOverlay" class="oe-buy-now-overlay" hidden>
    <div id="buyNowBackdrop" class="oe-buy-now-backdrop"></div>

    <section class="oe-buy-now-sheet"
             role="dialog"
             aria-modal="true"
             aria-labelledby="buyNowTitle"
             tabindex="-1">

        <button type="button" id="buyNowClose"
                class="oe-buy-now-close"
                aria-label="Đóng bảng Mua ngay">
            <i class="bi bi-x-lg"></i>
        </button>

        <form id="buyNowForm" method="post"
              action="${pageContext.request.contextPath}/cart">
            <input type="hidden" name="action" value="buyNow">
            <input type="hidden" name="csrfToken" value="${cartCsrfToken}">
            <input type="hidden" name="productId" value="${product.productId}">
            <input type="hidden" id="buyNowVariantId" name="variantId">

            <div class="oe-buy-now-scroll">
                <div class="oe-buy-now-head">
                    <div class="oe-buy-now-image">
                        <img id="buyNowImage"
                             alt="Hình ảnh phiên bản đang chọn" hidden>
                        <i id="buyNowImagePlaceholder" class="bi bi-image fs-1"></i>
                    </div>
                    <div>
                        <div class="oe-buy-now-product" id="buyNowTitle">
                            <c:out value="${product.productName}"/>
                        </div>
                        <div class="oe-buy-now-price" id="buyNowPrice">Chọn phiên bản</div>
                        <span class="oe-buy-now-original" id="buyNowOriginalPrice" hidden></span>
                        <div class="oe-buy-now-stock" id="buyNowStock">Chọn phiên bản để xem tồn kho</div>
                    </div>
                </div>

                <div class="oe-buy-now-section">
                    <div class="oe-buy-now-label">Chọn phiên bản</div>
                    <div id="buyNowVariantOptions" class="oe-buy-now-variants">
                        <c:forEach items="${variants}" var="variant">
                            <button type="button"
                                    class="oe-buy-now-variant"
                                    data-variant-id="${variant.variantId}"
                                    data-price="${variant.price}"
                                    data-original-price="${variant.originalPrice}"
                                    data-stock="${variant.availableQuantity}"
                                    data-active="${product.sellable and variant.active}"
                                    aria-pressed="false"
                                    ${not product.sellable ? 'disabled' : ''}>
                                <c:choose>
                                    <c:when test="${not empty variant.attributeValues}">
                                        <c:forEach items="${variant.attributeValues}"
                                                   var="attr" varStatus="s">
                                            <c:if test="${not s.first}"> · </c:if>
                                            <c:out value="${attr.displayValue}"/>
                                        </c:forEach>
                                    </c:when>
                                    <c:otherwise>Phiên bản #${variant.variantId}</c:otherwise>
                                </c:choose>
                                <c:choose>
                                    <c:when test="${not variant.active}"> · Ngừng kinh doanh</c:when>
                                    <c:when test="${variant.availableQuantity le 0}"> · Hết hàng</c:when>
                                </c:choose>
                            </button>
                        </c:forEach>
                    </div>
                </div>

                <div class="oe-buy-now-section">
                    <div class="oe-buy-now-quantity-row">
                        <label class="oe-buy-now-label mb-0" for="buyNowQuantity">Số lượng</label>
                        <div class="oe-buy-now-quantity">
                            <button type="button" id="buyNowMinus" aria-label="Giảm số lượng">−</button>
                            <input id="buyNowQuantity" type="number" name="quantity"
                                   min="1" step="1" value="1" inputmode="numeric" required>
                            <button type="button" id="buyNowPlus" aria-label="Tăng số lượng">+</button>
                        </div>
                    </div>
                    <small id="buyNowQuantityHint" class="text-muted d-block mt-2"
                           role="status">Chọn phiên bản để nhập số lượng.</small>
                </div>
            </div>

            <div class="oe-buy-now-footer">
                <div class="oe-buy-now-total">
                    <span>Tổng cộng</span>
                    <strong id="buyNowTotal">0 ₫</strong>
                </div>
                <button id="buyNowConfirm" type="submit"
                        class="oe-buy-now-submit" disabled>
                    MUA NGAY
                </button>
            </div>
        </form>
    </section>
</div>

<script>

    (function () {

        "use strict";
        // =========================================
        // 1. DOM ELEMENTS
        // =========================================

        const page =
                document.getElementById("productDetailPage");

        if (!page) {
            return;
        }

        const lifecycle = new AbortController();
        const signal = lifecycle.signal;
        document.addEventListener("turbo:before-render", function () {
            const dialog = document.getElementById("productLightbox");
            if (dialog?.open)
                dialog.close();
            lifecycle.abort();
        }, {once: true, signal});

        const contextPath =
                page.dataset.contextPath || "";

        const mainImage =
                document.getElementById("mainProductImage");

        const galleryPlaceholder =
                document.getElementById("galleryPlaceholder");

        const galleryCount =
                document.getElementById("galleryCount");

        const galleryThumbnails =
                document.getElementById("galleryThumbnails");

        const gallerySourceLabel =
                document.getElementById("gallerySourceLabel");

        const galleryPrev =
                document.getElementById("galleryPrev");

        const galleryNext =
                document.getElementById("galleryNext");

        const lightbox =
                document.getElementById("productLightbox");

        const lightboxImage =
                document.getElementById("lightboxImage");

        const lightboxPrev =
                document.getElementById("lightboxPrev");

        const lightboxNext =
                document.getElementById("lightboxNext");

        const lightboxClose =
                document.getElementById("lightboxClose");

        const lightboxCounter =
                document.getElementById("lightboxCounter");

        const displayPrice =
                document.getElementById("displayPrice");

        const displayOriginalPrice =
                document.getElementById("displayOriginalPrice");

        const displayDiscount =
                document.getElementById("displayDiscount");

        const displayStock =
                document.getElementById("displayStock");

        const btnAddToCart =
                document.getElementById("btnAddToCart");

        const btnBuyNow =
                document.getElementById("btnBuyNow");


        const purchaseForm = document.getElementById("addToCartForm");
        const discontinued = page.dataset.discontinued === "true";
        const purchaseAllowed = !discontinued && purchaseForm.dataset.canBuy === "true";
        purchaseForm.addEventListener("submit", function (event) {
            if (!purchaseAllowed || btnAddToCart.disabled) {
                event.preventDefault();
            }
        });

        const addToCartText =
                document.getElementById("addToCartText");

        const variantRadios =
                Array.from(
                        page.querySelectorAll(".variant-radio")
                        );

        let currentGallery = [];

        let currentImageIndex = 0;


        let currentVariantId =
                page.dataset.selectedVariant || null;

// Giữ lại phiên bản sản phẩm sau khi thêm vào giỏ
        const variantFromUrl = new URLSearchParams(
                window.location.search
                ).get("variantId");

        if (variantFromUrl && variantRadios.some(function (radio) {
            return String(radio.value) === variantFromUrl
                    && !radio.disabled;
        })) {
            currentVariantId = variantFromUrl;
        }


        // =========================================
        // 2. XỬ LÝ ĐƯỜNG DẪN ẢNH
        // =========================================

        function resolveImageUrl(path) {

            if (!path) {
                return "";
            }

            const value = String(path).trim();

            if (!value) {
                return "";
            }

            // Cho phép ảnh HTTP và HTTPS.

            if (/^https?:\/\//i.test(value)) {

                try {

                    const url = new URL(value);

                    if (url.protocol === "http:"
                            || url.protocol === "https:") {

                        return url.href;
                    }

                } catch (error) {

                    return "";
                }
            }

            // Không chấp nhận URL dạng protocol-relative
            // hoặc những protocol không phù hợp.

            if (value.startsWith("//")
                    || value.includes("\\")
                    || /^[a-z][a-z0-9+.-]*:/i.test(value)) {

                return "";
            }

            return contextPath
                    + "/"
                    + value.replace(/^\/+/, "");
        }

        function resolveStaticImages() {

            page.querySelectorAll("[data-resolve-image]")
                    .forEach(function (img) {

                        const url = resolveImageUrl(
                                img.dataset.resolveImage
                                );

                        if (url) {

                            img.addEventListener(
                                    "error",
                                    function () {

                                        img.hidden = true;
                                    }
                            );

                            img.hidden = false;
                            img.src = url;
                        }
                    });
        }

        // =========================================
        // 3. ĐỌC GALLERY
        // =========================================

        function readGallery(container) {

            if (!container) {

                return [];
            }

            const images = [];

            container.querySelectorAll(".gallery-data-item")
                    .forEach(function (item) {

                        const url = resolveImageUrl(
                                item.dataset.url
                                );

                        if (!url) {
                            return;
                        }

                        images.push({

                            url: url,
                            displayUrl: resolveImageUrl(item.dataset.displayUrl) || url,
                            thumbUrl: resolveImageUrl(item.dataset.thumbUrl) || url,

                            alt: item.dataset.alt
                                    || "Ảnh sản phẩm"

                        });
                    });

            return images;
        }

        function uniqueImages(images) {

            const seen = new Set();

            return images.filter(function (image) {

                if (!image
                        || !image.url
                        || seen.has(image.url)) {

                    return false;
                }

                seen.add(image.url);

                return true;
            });
        }

        const productGallery = uniqueImages(
                readGallery(
                        document.getElementById(
                                "productGalleryData"
                                )
                        )
                );

        const variantGalleries = new Map();

        page.querySelectorAll(".variant-gallery-record")
                .forEach(function (container) {

                    variantGalleries.set(
                            String(container.dataset.variantId),
                            uniqueImages(readGallery(container))
                            );
                });

        // =========================================
        // 4. HIỂN THỊ GALLERY
        // =========================================

        function updateGalleryControls() {

            const multiple = currentGallery.length > 1;

            galleryPrev.hidden = !multiple;

            galleryNext.hidden = !multiple;

            lightboxPrev.hidden = !multiple;

            lightboxNext.hidden = !multiple;
        }

        function updateLightbox() {

            if (!currentGallery.length) {

                return;
            }

            const image =
                    currentGallery[currentImageIndex];

            lightboxImage.src = image.url;

            lightboxImage.alt = image.alt;

            lightboxCounter.textContent =
                    (currentImageIndex + 1)
                    + "/"
                    + currentGallery.length;
        }

        function selectGalleryImage(index) {

            if (!currentGallery.length) {

                return;
            }

            currentImageIndex =
                    (index + currentGallery.length)
                    % currentGallery.length;

            const image =
                    currentGallery[currentImageIndex];

            mainImage.hidden = false;

            galleryPlaceholder.hidden = true;

            const displayUrl = image.displayUrl || image.url;
            if (mainImage.getAttribute("src") !== displayUrl) {
                mainImage.src = displayUrl;
            }

            mainImage.alt = image.alt;

            galleryCount.hidden = false;

            galleryCount.textContent =
                    (currentImageIndex + 1)
                    + "/"
                    + currentGallery.length;

            galleryThumbnails
                    .querySelectorAll(".gallery-thumb-button")
                    .forEach(function (button, buttonIndex) {

                        button.classList.toggle(
                                "active",
                                buttonIndex === currentImageIndex
                                );

                        button.setAttribute(
                                "aria-pressed",
                                String(
                                        buttonIndex
                                        === currentImageIndex
                                        )
                                );
                    });

            updateGalleryControls();

            updateLightbox();
        }

        function renderGallery(images, hasVariantImages) {

            currentGallery = uniqueImages(images);

            currentImageIndex = 0;

            galleryThumbnails.replaceChildren();

            if (!currentGallery.length) {

                mainImage.hidden = true;

                mainImage.removeAttribute("src");

                galleryPlaceholder.hidden = false;

                galleryCount.hidden = true;

                gallerySourceLabel.textContent =
                        "Sản phẩm chưa có hình ảnh.";

                updateGalleryControls();

                return;
            }

            currentGallery.forEach(function (image, index) {

                const button =
                        document.createElement("button");

                button.type = "button";

                button.className =
                        "gallery-thumb-button";

                button.setAttribute(
                        "aria-label",
                        "Xem ảnh " + (index + 1)
                        );

                const img =
                        document.createElement("img");

                img.loading = "lazy";
                img.decoding = "async";
                img.src = image.thumbUrl || image.url;

                img.alt = image.alt;

                button.appendChild(img);

                button.addEventListener(
                        "click",
                        function () {

                            selectGalleryImage(index);
                        }
                );

                galleryThumbnails.appendChild(button);
            });

            gallerySourceLabel.textContent =
                    hasVariantImages
                    ? "Ảnh phiên bản và ảnh chung của sản phẩm"
                    : "Hình ảnh chung của sản phẩm";

            selectGalleryImage(0);
        }

        // =========================================
        // 5. ĐỔI GALLERY THEO VARIANT
        // =========================================

        function updateVariantGallery(variantId) {

            const variantImages =
                    variantGalleries.get(String(variantId))
                    || [];

            const combinedImages = [

                ...variantImages,

                ...productGallery

            ];

            renderGallery(
                    combinedImages,
                    variantImages.length > 0
                    );
        }

        // =========================================
        // 6. LIGHTBOX
        // =========================================

        function moveGalleryImage(direction) {

            selectGalleryImage(
                    currentImageIndex + direction
                    );
        }

        function openLightbox() {

            if (!currentGallery.length
                    || typeof lightbox.showModal !== "function") {

                return;
            }

            updateLightbox();

            if (!lightbox.open) {

                lightbox.showModal();
            }
        }

        function closeLightbox() {

            if (lightbox.open) {

                lightbox.close();

                mainImage.focus();
            }
        }

        galleryPrev.addEventListener(
                "click",
                function () {

                    moveGalleryImage(-1);
                }
        );

        galleryNext.addEventListener(
                "click",
                function () {

                    moveGalleryImage(1);
                }
        );

        lightboxPrev.addEventListener(
                "click",
                function () {

                    moveGalleryImage(-1);
                }
        );

        lightboxNext.addEventListener(
                "click",
                function () {

                    moveGalleryImage(1);
                }
        );

        lightboxClose.addEventListener(
                "click",
                closeLightbox
                );

        mainImage.addEventListener(
                "click",
                openLightbox
                );

        mainImage.addEventListener(
                "error",
                function () {

                    mainImage.hidden = true;

                    galleryPlaceholder.hidden = false;
                }
        );

        mainImage.addEventListener(
                "keydown",
                function (event) {

                    if (event.key === "Enter"
                            || event.key === " ") {

                        event.preventDefault();

                        openLightbox();
                    }
                }
        );

        lightbox.addEventListener(
                "click",
                function (event) {

                    if (event.target === lightbox) {

                        const bounds =
                                lightbox.getBoundingClientRect();

                        if (event.clientX < bounds.left
                                || event.clientX > bounds.right
                                || event.clientY < bounds.top
                                || event.clientY > bounds.bottom) {

                            closeLightbox();
                        }
                    }
                }
        );

        document.addEventListener(
                "keydown",
                function (event) {

                    if (!lightbox.open) {
                        return;
                    }

                    if (event.key === "ArrowLeft") {

                        event.preventDefault();

                        moveGalleryImage(-1);
                    }

                    if (event.key === "ArrowRight") {

                        event.preventDefault();

                        moveGalleryImage(1);
                    }
                }, {signal}
        );

        // =========================================
        // 7. ĐỊNH DẠNG GIÁ
        // =========================================

        function formatPrice(value) {

            return new Intl.NumberFormat(
                    "vi-VN",
                    {
                        maximumFractionDigits: 0
                    }
            ).format(value) + " ₫";
        }

        function parseOptionalPrice(value) {

            if (value === null
                    || value === undefined
                    || String(value).trim() === "") {

                return null;
            }

            const price = Number(value);

            return Number.isFinite(price)
                    ? price
                    : null;
        }

        // =========================================
        // 8. CẬP NHẬT THÔNG TIN VARIANT
        // =========================================


        function updateVariantInfo(radio) {

            const cartVariantInput =
                    document.getElementById("cartVariantId");

            cartVariantInput.value =
                    radio ? radio.value : "";

            // Mac dinh khoa hai nut
            btnAddToCart.disabled = true;
            btnBuyNow.disabled = true;

            displayOriginalPrice.hidden = true;
            displayDiscount.hidden = true;

            if (discontinued) {
                cartVariantInput.value = "";
                displayPrice.textContent = "Ngừng kinh doanh";
                displayStock.className = "mt-3 fw-medium text-secondary";
                displayStock.textContent = "Sản phẩm này đã ngừng kinh doanh.";
                addToCartText.textContent = "NGỪNG KINH DOANH";
                return;
            }

            if (!radio) {

                displayPrice.textContent = "Liên hệ";

                displayStock.className =
                        "mt-3 fw-medium text-muted";

                displayStock.textContent =
                        "Chưa có phiên bản kinh doanh";

                addToCartText.textContent =
                        "TẠM HẾT HÀNG";

                return;
            }

            const active =
                    radio.dataset.active === "true";

            const price =
                    Number(radio.dataset.price);

            const originalPrice =
                    parseOptionalPrice(
                            radio.dataset.originalPrice
                            );

            const availableQuantity =
                    Number(radio.dataset.stock) || 0;

            // Phien ban ngung ban
            if (!active) {
                cartVariantInput.value = "";

                displayPrice.textContent =
                        "Ngừng kinh doanh";

                displayStock.className =
                        "mt-3 fw-medium text-secondary";

                displayStock.textContent =
                        "Phiên bản này đã ngừng kinh doanh";

                addToCartText.textContent =
                        "NGỪNG KINH DOANH";

                return;
            }

            // Cap nhat gia
            displayPrice.textContent =
                    formatPrice(price);

            if (originalPrice !== null
                    && originalPrice > price
                    && originalPrice > 0) {

                displayOriginalPrice.hidden = false;

                displayOriginalPrice.textContent =
                        formatPrice(originalPrice);

                const discount = Math.round(
                        (originalPrice - price)
                        / originalPrice * 100
                        );

                displayDiscount.hidden = false;

                displayDiscount.textContent =
                        "-" + discount + "%";
            }

            // Phien ban con hang
            if (availableQuantity > 0) {

                displayStock.className =
                        "mt-3 fw-medium text-success";

                displayStock.textContent =
                        "Còn "
                        + availableQuantity
                        + " sản phẩm";


                btnAddToCart.disabled = !purchaseAllowed;
                btnBuyNow.disabled = !purchaseAllowed;

                addToCartText.textContent = "THÊM VÀO GIỎ HÀNG";

            } else {

                // Het hang: khoa ca hai nut
                cartVariantInput.value = "";
                btnAddToCart.disabled = true;
                btnBuyNow.disabled = true;

                displayStock.className =
                        "mt-3 fw-medium text-danger";

                displayStock.textContent =
                        "Hết hàng";

                addToCartText.textContent =
                        "TẠM HẾT HÀNG";
            }
        }

        // =========================================
        // 9. CHỌN VARIANT
        // =========================================

        function updateSpecifications(variantId) {
            const base = document.getElementById("baseSpecData");
            const featured = document.getElementById("featuredSpecsContent");
            const section = document.getElementById("featuredSpecifications");
            const groups = document.getElementById("specGroupsContent");
            if (!base || !featured || !section || !groups) return;
            const rows = new Map();
            base.querySelectorAll(".spec-data-row").forEach(function (el) {
                rows.set(el.dataset.id, {
                    id: Number(el.dataset.id), name: el.dataset.name, value: el.dataset.value,
                    group: el.dataset.group, order: Number(el.dataset.order), rank: Number(el.dataset.rank)
                });
            });
            document.querySelectorAll("#variantData .variant-record").forEach(function (record) {
                if (record.dataset.variantId !== String(variantId)) return;
                record.querySelectorAll(".variant-attribute-record").forEach(function (el) {
                    if (!el.dataset.value || !el.dataset.value.trim()) return;
                    rows.set(el.dataset.attributeId, {
                        id: Number(el.dataset.attributeId), name: el.dataset.name, value: el.dataset.value,
                        group: el.dataset.specGroup, order: Number(el.dataset.specOrder),
                        rank: Number(el.dataset.specRank)
                    });
                });
            });
            const ordered = Array.from(rows.values()).sort(function (a, b) {
                return a.order - b.order || a.id - b.id;
            });
            function makeRow(row) {
                const line = document.createElement("div");
                line.className = "spec-row";
                const name = document.createElement("dt");
                const value = document.createElement("dd");
                name.textContent = row.name;
                value.textContent = row.value;
                line.append(name, value);
                return line;
            }
            featured.replaceChildren();
            ordered.slice().sort(function (a, b) {
                return a.rank - b.rank || a.order - b.order || a.id - b.id;
            }).slice(0, 6).forEach(function (row) { featured.appendChild(makeRow(row)); });
            section.hidden = ordered.length === 0;
            groups.replaceChildren();
            const byGroup = new Map();
            ordered.forEach(function (row) {
                if (!byGroup.has(row.group)) {
                    const group = document.createElement("section");
                    group.className = "spec-group";
                    const title = document.createElement("h3");
                    title.textContent = row.group;
                    const list = document.createElement("dl");
                    group.append(title, list);
                    groups.appendChild(group);
                    byGroup.set(row.group, list);
                }
                byGroup.get(row.group).appendChild(makeRow(row));
            });
            if (!ordered.length) {
                const empty = document.createElement("p");
                empty.className = "text-muted";
                empty.textContent = "Ch\u01b0a c\u00f3 th\u00f4ng s\u1ed1 k\u1ef9 thu\u1eadt.";
                groups.appendChild(empty);
            }
        }

        function selectVariantRadio(radio) {

            if (!radio) {
                return;
            }

            radio.checked = true;

            currentVariantId = String(radio.value);

            updateVariantInfo(radio);

            updateVariantGallery(currentVariantId);
            updateSpecifications(currentVariantId);

            updateVariantPageIdentity(currentVariantId);
        }

        function updateVariantPageIdentity(variantId) {

            const title = document.getElementById("productTitle");
            const baseTitle = document.getElementById("productTitleBase");
            const variantTitle = document.getElementById("productVariantTitle");
            const breadcrumb = document.getElementById(
                    "productBreadcrumbName");
            const record = Array.from(document.querySelectorAll(
                    "#variantData .variant-record"))
                    .find(function (item) {
                        return item.dataset.variantId === String(variantId);
                    });

            if (!title) {
                return;
            }

            const baseName = baseTitle
                    ? baseTitle.textContent.trim()
                    : "";
            const attributes = record
                    ? Array.from(record.querySelectorAll(
                            ".variant-attribute-record"))
                    : [];
            const normalizeName = function (name) {
                return String(name || "")
                        .normalize("NFD")
                        .replace(/[\u0300-\u036f]/g, "")
                        .replace(/đ/gi, "d")
                        .toLowerCase();
            };
            const isColor = function (attribute) {
                const name = normalizeName(attribute.dataset.name);
                return name.includes("mau") || name.includes("color");
            };
            const capacities = attributes
                    .filter(function (attribute) {
                        return !isColor(attribute) && attribute.dataset.value;
                    })
                    .map(function (attribute) {
                        return attribute.dataset.value.trim();
                    })
                    .slice(0, 3);
            const colors = attributes
                    .filter(function (attribute) {
                        return isColor(attribute) && attribute.dataset.value;
                    })
                    .map(function (attribute) {
                        return attribute.dataset.value.trim();
                    });
            const variantName = capacities.join("/")
                    + (colors.length ? " " + colors.join(" ") : "");

            if (variantTitle) {
                variantTitle.textContent = variantName;
                variantTitle.hidden = !variantName;
            }
            if (breadcrumb) {
                breadcrumb.textContent = baseName
                        + (variantName ? " · " + variantName : "");
            }

            const url = new URL(window.location.href);
            url.searchParams.set("variantId", String(variantId));
            window.history.replaceState({}, "", url);
        }

        variantRadios.forEach(function (radio) {

            radio.addEventListener(
                    "change",
                    function () {

                        if (!radio.disabled) {

                            selectVariantRadio(radio);
                        }
                    }
            );
        });

        // =========================================
        // 10. CHỌN VARIANT THEO NHÓM THUỘC TÍNH
        // =========================================

        function setupGroupedVariantSelector() {

            const container =
                    document.getElementById("variantGroups");

            const fallback =
                    document.getElementById("variantFallback");

            const dataBox =
                    document.getElementById("variantData");

            const notice =
                    document.getElementById("variantNotice");

            const summary =
                    document.getElementById(
                            "variantSelectionSummary"
                            );

            if (!container || !fallback || !dataBox) {

                return;
            }

            const radioById = new Map();

            variantRadios.forEach(function (radio) {

                radioById.set(
                        String(radio.value),
                        radio
                        );
            });

            const variants = [];

            const attributeNames = new Map();

            dataBox.querySelectorAll(".variant-record")
                    .forEach(function (node) {

                        const id =
                                String(node.dataset.variantId);

                        const radio =
                                radioById.get(id);

                        if (!radio) {
                            return;
                        }

                        const attrs = new Map();

                        node.querySelectorAll(
                                ".variant-attribute-record"
                                ).forEach(function (attr) {

                            const attrId =
                                    String(
                                            attr.dataset.attributeId
                                            );

                            const name =
                                    String(
                                            attr.dataset.name || ""
                                            ).trim();

                            const value =
                                    String(
                                            attr.dataset.value || ""
                                            ).trim();

                            if (!attrId || !value) {

                                return;
                            }

                            attrs.set(attrId, value);

                            attributeNames.set(
                                    attrId,
                                    name || "Thuộc tính " + attrId
                                    );
                        });

                        variants.push({

                            id: id,

                            radio: radio,

                            active:
                                    radio.dataset.active === "true",

                            stock:
                                    Number(radio.dataset.stock) || 0,

                            attrs: attrs

                        });
                    });

            // Không có thuộc tính thì dùng danh sách
            // phiên bản dự phòng.

            if (!variants.length
                    || variants.some(function (item) {

                        return item.attrs.size === 0;
                    })) {

                return;
            }

            const attributeIds =
                    Array.from(variants[0].attrs.keys());

            // Nếu các Variant có bộ thuộc tính khác nhau,
            // tiếp tục sử dụng danh sách dự phòng.

            const invalidStructure =
                    variants.some(function (item) {

                        return item.attrs.size
                                !== attributeIds.length

                                || attributeIds.some(function (id) {

                                    return !item.attrs.has(id);
                                });
                    });

            if (invalidStructure) {

                return;
            }

            // Nếu nhiều Variant có cùng bộ giá trị
            // thuộc tính thì giữ lựa chọn trực tiếp.

            const signatures = new Set();

            for (const variant of variants) {

                const signature = JSON.stringify(
                        attributeIds.map(function (id) {

                            return variant.attrs.get(id);
                        })
                        );

                if (signatures.has(signature)) {

                    return;
                }

                signatures.add(signature);
            }

            const buttons = [];

            function getCurrentVariant() {

                return variants.find(function (item) {

                    return item.id === currentVariantId;
                });
            }

            function normalizeAttributeName(name) {

                return String(name || "")
                        .normalize("NFD")
                        .replace(/[\u0300-\u036f]/g, "")
                        .replace(/đ/gi, "d")
                        .toLowerCase()
                        .trim();
            }

            function attributePriority(id) {

                const name = normalizeAttributeName(
                        attributeNames.get(id)
                        );

                if (name.includes("dung luong")
                        || name.includes("luu tru")) {

                    return 0;
                }

                if (name.includes("ram")) {

                    return 1;
                }

                if (name.includes("mau sac")) {

                    return 3;
                }

                return 2;
            }

            attributeIds.sort(function (a, b) {

                return attributePriority(a)
                        - attributePriority(b);
            });

            function updateButtonState() {

                const current = getCurrentVariant();

                buttons.forEach(function (button) {

                    const selected =
                            current
                            && current.attrs.get(
                                    button.dataset.attributeId
                                    ) === button.dataset.attributeValue;

                    button.setAttribute(
                            "aria-pressed",
                            String(Boolean(selected))
                            );
                });

                if (current && summary) {

                    summary.textContent =
                            "Phiên bản: "
                            + attributeIds.map(function (id) {

                                return attributeNames.get(id)
                                        + ": "
                                        + current.attrs.get(id);

                            }).join(" · ");

                    summary.hidden = false;
                }
            }

            attributeIds.forEach(function (attributeId) {

                const group =
                        document.createElement("div");

                group.className = "variant-group";

                const title =
                        document.createElement("div");

                title.className =
                        "variant-group-title";

                title.textContent =
                        attributeNames.get(attributeId);

                const options =
                        document.createElement("div");

                options.className =
                        "variant-options";

                const values = new Set();

                variants.forEach(function (variant) {

                    values.add(
                            variant.attrs.get(attributeId)
                            );
                });

                values.forEach(function (value) {

                    const matching =
                            variants.filter(function (variant) {

                                return variant.attrs.get(
                                        attributeId
                                        ) === value;
                            });

                    const available =
                            matching.filter(function (variant) {

                                return variant.active
                                        && variant.stock > 0;
                            });

                    const button =
                            document.createElement("button");

                    button.type = "button";

                    button.className =
                            "variant-option";

                    button.dataset.attributeId =
                            attributeId;

                    button.dataset.attributeValue =
                            value;

                    button.disabled = !matching.length;
                    button.setAttribute(
                            "aria-pressed",
                            "false"
                            );

                    // Hiển thị thumbnail cho màu sắc.

                    const attributeName =
                            normalizeAttributeName(
                                    attributeNames.get(attributeId)
                                    );

                    if (attributeName.includes("mau sac")) {

                        const imageVariant =
                                matching.find(function (item) {

                                    const images =
                                            variantGalleries.get(item.id);

                                    return images
                                            && images.length > 0;
                                });

                        if (imageVariant) {

                            const img =
                                    document.createElement("img");

                            img.className =
                                    "variant-color-thumb";

                            img.src =
                                    variantGalleries
                                    .get(imageVariant.id)[0].url;

                            img.alt = "";

                            img.addEventListener(
                                    "error",
                                    function () {

                                        img.remove();
                                    }
                            );

                            button.appendChild(img);
                        }
                    }

                    const label =
                            document.createElement("span");

                    label.textContent = value;

                    if (!available.length) {

                        const hasActive =
                                matching.some(function (item) {

                                    return item.active;
                                });

                        label.textContent += hasActive
                                ? " (Hết hàng)"
                                : " (Ngừng bán)";
                    }

                    button.appendChild(label);

                    button.addEventListener(
                            "click",
                            function () {

                                if (!matching.length) {
                                    return;
                                }

                                const current =
                                        getCurrentVariant();

                                // Ưu tiên phiên bản giữ được
                                // nhiều thuộc tính đã chọn nhất.

                                function score(candidate) {

                                    if (!current) {

                                        return 0;
                                    }

                                    return attributeIds.reduce(
                                            function (total, id) {

                                                if (id !== attributeId
                                                        && candidate.attrs.get(id)
                                                        === current.attrs.get(id)) {

                                                    return total + 1;
                                                }

                                                return total;
                                            },
                                            0
                                            );
                                }

                                const sorted =
                                        matching.slice().sort(
                                        function (a, b) {

                                            return score(b)
                                                    - score(a);
                                        }
                                );

                                const selected = sorted[0];

                                const changedOthers =
                                        current
                                        && attributeIds.some(
                                                function (id) {

                                                    return id !== attributeId

                                                            && selected.attrs.get(id)
                                                            !== current.attrs.get(id);
                                                }
                                        );

                                selectVariantRadio(
                                        selected.radio
                                        );

                                if (notice) {

                                    notice.hidden = !changedOthers;

                                    notice.textContent =
                                            changedOthers

                                            ? "Tổ hợp này không tồn tại. Vui lòng kiểm tra lại các thuộc tính đã chọn."

                                            : "";
                                }

                                updateButtonState();
                            }
                    );

                    buttons.push(button);

                    options.appendChild(button);
                });

                group.appendChild(title);

                group.appendChild(options);

                container.appendChild(group);
            });

            if (buttons.length > 0) {

                container.hidden = false;

                fallback.hidden = true;

                updateButtonState();

                variantRadios.forEach(function (radio) {

                    radio.addEventListener(
                            "change",
                            updateButtonState
                            );
                });
            }
        }

        // =========================================
        // 11. MỞ RỘNG MÔ TẢ
        // =========================================

        function setupDescriptionToggle() {

            const content =
                    document.getElementById("descContent");

            const overlay =
                    document.getElementById("descOverlay");

            const button =
                    document.getElementById("btnToggleDesc");

            if (!content || !overlay || !button) {

                return;
            }

            let expanded = false;

            function updateDescription() {

                content.classList.remove("collapsed");

                const shouldCollapse =
                        content.scrollHeight > 250;

                if (!shouldCollapse) {

                    overlay.hidden = true;

                    button.hidden = true;

                    button.setAttribute(
                            "aria-expanded",
                            "true"
                            );

                    return;
                }

                content.classList.toggle(
                        "collapsed",
                        !expanded
                        );

                overlay.hidden = expanded;

                button.hidden = false;

                button.textContent =
                        expanded
                        ? "Thu gọn"
                        : "Xem thêm";

                button.setAttribute(
                        "aria-expanded",
                        String(expanded)
                        );
            }

            button.addEventListener(
                    "click",
                    function () {

                        expanded = !expanded;

                        updateDescription();

                        if (!expanded) {

                            content.scrollIntoView({

                                behavior: "smooth",

                                block: "start"

                            });
                        }
                    }
            );

            window.addEventListener(
                    "resize",
                    updateDescription, {signal}
            );

            content.querySelectorAll("img")
                    .forEach(function (img) {

                        img.addEventListener(
                                "load",
                                updateDescription
                                );
                    });

            updateDescription();
        }

        // =========================================
        // BUY NOW POPUP - khong dung AJAX
        // =========================================
        function setupBuyNowPopup() {
            const overlay = document.getElementById("buyNowOverlay");
            const backdrop = document.getElementById("buyNowBackdrop");
            const closeButton = document.getElementById("buyNowClose");
            const form = document.getElementById("buyNowForm");
            const options = Array.from(document.querySelectorAll(".oe-buy-now-variant"));
            const variantInput = document.getElementById("buyNowVariantId");
            const priceText = document.getElementById("buyNowPrice");
            const originalText = document.getElementById("buyNowOriginalPrice");
            const stockText = document.getElementById("buyNowStock");
            const image = document.getElementById("buyNowImage");
            const placeholder = document.getElementById("buyNowImagePlaceholder");
            const quantityInput = document.getElementById("buyNowQuantity");
            const quantityHint = document.getElementById("buyNowQuantityHint");
            const minus = document.getElementById("buyNowMinus");
            const plus = document.getElementById("buyNowPlus");
            const totalText = document.getElementById("buyNowTotal");
            const confirmButton = document.getElementById("buyNowConfirm");

            if (!overlay || !form || !options.length) {
                return;
            }

            let currentOption = null;
            let submitting = false;

            function getStock() {
                return currentOption && currentOption.dataset.active === "true"
                        ? Math.max(0, Number(currentOption.dataset.stock) || 0) : 0;
            }

            function closePopup() {
                if (submitting) {
                    return;
                }
                overlay.hidden = true;
                document.body.classList.remove("oe-buy-now-open");
                btnBuyNow.focus();
            }

            function unavailableReason() {
                if (!currentOption)
                    return "Vui lòng chọn phiên bản.";
                if (currentOption.dataset.active !== "true")
                    return "Phiên bản này đã ngừng kinh doanh.";
                return getStock() > 0 ? "" : "Phiên bản này đã hết hàng.";
            }

            function updateQuantity() {
                const stock = getStock();
                const raw = quantityInput.value.trim();
                const quantity = Number(raw);
                const valid = purchaseAllowed && currentOption !== null
                        && !currentOption.disabled && currentOption.dataset.active === "true"
                        && raw !== ""
                        && Number.isSafeInteger(quantity)
                        && quantity >= 1
                        && quantity <= stock;

                confirmButton.disabled = !valid || submitting;
                minus.disabled = stock <= 0 || !Number.isFinite(quantity) || quantity <= 1;
                plus.disabled = stock <= 0 || quantity >= stock;

                const unitPrice = currentOption
                        ? Number(currentOption.dataset.price) || 0 : 0;
                totalText.textContent = formatPrice(valid ? unitPrice * quantity : 0);

                quantityHint.textContent = unavailableReason() || (valid
                        ? "Kho: " + stock + " sản phẩm."
                        : "Số lượng phải từ 1 đến " + stock + ".");
                quantityHint.className = valid
                        ? "text-muted d-block mt-2" : "text-danger d-block mt-2";
            }

            function updateImage(variantId) {
                const variantImages = variantGalleries.get(String(variantId)) || [];
                const imageData = variantImages[0] || productGallery[0];
                image.hidden = true;
                placeholder.hidden = false;
                image.removeAttribute("src");

                if (imageData && imageData.url) {
                    image.onload = function () {
                        image.hidden = false;
                        placeholder.hidden = true;
                    };
                    image.onerror = function () {
                        image.hidden = true;
                        placeholder.hidden = false;
                    };
                    image.src = imageData.url;
                }
            }

            function chooseOption(option) {
                if (!option || option.disabled) {
                    return;
                }
                currentOption = option;
                variantInput.value = option.dataset.variantId;
                options.forEach(function (item) {
                    item.setAttribute("aria-pressed", String(item === option));
                });

                const stock = getStock();
                const price = Number(option.dataset.price) || 0;
                const original = Number(option.dataset.originalPrice);
                priceText.textContent = formatPrice(price);
                originalText.hidden = !Number.isFinite(original) || original <= price;
                originalText.textContent = originalText.hidden ? "" : formatPrice(original);
                stockText.textContent = unavailableReason() || ("Kho: " + stock + " sản phẩm");
                quantityInput.disabled = stock <= 0;

                // Giữ số lượng khách đã nhập nếu còn hợp lệ ở phiên bản mới.
                const currentQty = Number(quantityInput.value);
                quantityInput.max = String(Math.max(1, stock));
                quantityInput.value = String(
                        Number.isSafeInteger(currentQty) && currentQty > 0
                        ? Math.min(currentQty, Math.max(1, stock)) : 1
                        );
                updateImage(variantInput.value);
                updateQuantity();
            }

            function openPopup() {
                if (!purchaseAllowed || btnBuyNow.disabled) {
                    return;
                }
                submitting = false;
                confirmButton.textContent = "MUA NGAY";
                quantityInput.value = "1";
                overlay.hidden = false;
                document.body.classList.add("oe-buy-now-open");

                const currentId = document.getElementById("cartVariantId").value;
                const firstOption = options.find(function (option) {
                    return option.dataset.variantId === currentId && !option.disabled;
                });
                if (!firstOption) {
                    closePopup();
                    return;
                }
                chooseOption(firstOption);
                closeButton.focus();
            }

            btnBuyNow.addEventListener("click", openPopup);
            closeButton.addEventListener("click", closePopup);
            backdrop.addEventListener("click", closePopup);
            document.addEventListener("keydown", function (event) {
                if (event.key === "Escape" && !overlay.hidden) {
                    closePopup();
                }
            }, {signal});

            options.forEach(function (option) {
                option.addEventListener("click", function () {
                    chooseOption(option);
                });
            });

            minus.addEventListener("click", function () {
                const qty = Number(quantityInput.value) || 1;
                quantityInput.value = String(Math.max(1, qty - 1));
                updateQuantity();
            });
            plus.addEventListener("click", function () {
                const qty = Number(quantityInput.value) || 1;
                quantityInput.value = String(Math.min(getStock(), qty + 1));
                updateQuantity();
            });
            quantityInput.addEventListener("input", updateQuantity);
            quantityInput.addEventListener("change", function () {
                const qty = Number(quantityInput.value);
                if (!Number.isSafeInteger(qty) || qty < 1) {
                    quantityInput.value = "1";
                } else if (qty > getStock()) {
                    quantityInput.value = String(getStock());
                }
                updateQuantity();
            });

            form.addEventListener("submit", function (event) {
                updateQuantity();
                if (confirmButton.disabled || submitting || !variantInput.value) {
                    event.preventDefault();
                    return;
                }
                // Form POST binh thuong. CartServlet xu ly action=buyNow.
                submitting = true;
                confirmButton.disabled = true;
                confirmButton.textContent = "ĐANG CHUYỂN ĐẾN THANH TOÁN...";
            });
        }

        setupBuyNowPopup();

        // =========================================
        // 12. KHỞI TẠO TRANG
        // =========================================

        resolveStaticImages();

        let selectedRadio =
                variantRadios.find(function (radio) {

                    return String(radio.value)
                            === currentVariantId;
                });

        if (!selectedRadio) {

            selectedRadio =
                    variantRadios.find(function (radio) {

                        return !radio.disabled;
                    });
        }

        if (!selectedRadio) {

            selectedRadio =
                    variantRadios.find(function (radio) {

                        return radio.dataset.active === "true";
                    });
        }

        if (!selectedRadio && variantRadios.length) {

            selectedRadio = variantRadios[0];
        }

        if (selectedRadio) {

            selectVariantRadio(selectedRadio);

        } else {

            updateVariantInfo(null);

            renderGallery(
                    productGallery,
                    false
                    );
        }

        setupGroupedVariantSelector();

        setupDescriptionToggle();

    })();

</script>

<%@include file="/WEB-INF/include/footer.jsp"%>
