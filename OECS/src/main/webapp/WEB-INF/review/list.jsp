<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<style>
    .review-page {
        max-width: 900px;
        margin: 0 auto;
        padding-bottom: 30px;
    }

    .page-title {
        font-size: 1.55rem;
        font-weight: 700;
        color: #0f172a;
        margin-bottom: 4px;
    }

    .page-description {
        color: #64748b;
        font-size: 0.9rem;
    }

    .review-card {
        background: #ffffff;
        border: 1px solid #e2e8f0;
        border-radius: 14px;
        overflow: hidden;
        margin-bottom: 18px;
    }

    .review-card-header {
        padding: 20px 24px;
        border-bottom: 1px solid #e2e8f0;
    }

    .review-card-body {
        padding: 25px;
    }

    .review-card-title {
        color: #0f172a;
        font-size: 1rem;
        font-weight: 700;
        margin: 0;
    }

    .review-images {
        display: flex;
        flex-wrap: wrap;
        gap: 10px;
    }

    .review-images img {
        width: 90px;
        height: 90px;
        object-fit: cover;
        border-radius: 8px;
        border: 1px solid #e2e8f0;
    }

    .btn-save {
        background: #2563eb;
        color: white;
        border: none;
        border-radius: 8px;
        padding: 10px 17px;
        font-weight: 600;
        text-decoration: none;
    }

    .btn-save:hover {
        background: #1d4ed8;
        color: white;
    }

    .btn-back {
        padding: 9px 16px;
        border: 1px solid #cbd5e1;
        border-radius: 8px;
        background: white;
        color: #475569;
        text-decoration: none;
    }

    .btn-back:hover {
        background: #f8fafc;
        color: #0f172a;
    }
</style>

<link rel="stylesheet"
      href="${pageContext.request.contextPath}/assets/css/oecs-list-standard.css?v=1">

<div class="review-page oe-list-standard">

    <div class="mb-4">
        <h1 class="page-title">Đánh giá của tôi</h1>

        <div class="page-description">
            Xem lại, chỉnh sửa hoặc xóa đánh giá của bạn.
        </div>
    </div>

    <c:if test="${not empty sessionScope.successMessage}">
        <div class="alert alert-success">
            <c:out value="${sessionScope.successMessage}"/>
        </div>
        <c:remove var="successMessage" scope="session"/>
    </c:if>

    <c:if test="${not empty sessionScope.errorMessage}">
        <div class="alert alert-danger">
            <c:out value="${sessionScope.errorMessage}"/>
        </div>
        <c:remove var="errorMessage" scope="session"/>
    </c:if>

    <c:choose>
        <c:when test="${empty myReviews}">
            <div class="review-card">
                <div class="review-card-body text-center">
                    <p class="page-description mb-3">
                        Bạn chưa có đánh giá nào.
                    </p>

                    <a href="${pageContext.request.contextPath}/my-orders"
                       class="btn-save">Xem đơn hàng</a>
                </div>
            </div>
        </c:when>

        <c:otherwise>
            <c:forEach var="review" items="${myReviews}">
                <div class="review-card">

                    <div class="review-card-header">
                        <h5 class="review-card-title">
                            <i class="bi bi-star text-primary me-2"></i>
                            <c:out value="${review.productName}"/>
                        </h5>

                        <div class="page-description mt-2">
                            Mã đánh giá:
                            #<c:out value="${review.reviewId}"/>
                            -
                            <c:out value="${review.createdAt}"/>
                        </div>
                    </div>

                    <div class="review-card-body">
                        <div class="mb-3">
                            <c:forEach var="star" begin="1" end="5">
                                <span class="${star <= review.rating
                                               ? 'text-warning'
                                               : 'text-secondary'}">★</span>
                            </c:forEach>

                            <span class="page-description ms-2">
                                <c:out value="${review.rating}"/>/5 sao
                            </span>
                        </div>

                        <c:if test="${review.isHidden}">
                            <div class="mb-3">
                                <span class="badge bg-secondary">
                                    Đánh giá đang bị ẩn
                                </span>
                            </div>
                        </c:if>

                        <p class="mb-3"
                           style="white-space: pre-wrap; overflow-wrap: anywhere;"><c:out value="${review.comment}"/></p>

                        <c:if test="${not empty review.images}">
                            <div class="review-images mb-4">

                                <c:forEach var="img"
                                           items="${review.images}">

                                    <a href="${pageContext.request.contextPath}${fn:escapeXml(img)}"
                                       target="_blank"
                                       rel="noopener noreferrer">

                                        <img src="${pageContext.request.contextPath}${fn:escapeXml(img)}"
                                             alt="Ảnh đánh giá">
                                    </a>
                                </c:forEach>
                            </div>
                        </c:if>

                        <c:url var="editUrl" value="/review">
                            <c:param name="view" value="edit"/>
                            <c:param name="id"
                                     value="${review.reviewId}"/>
                        </c:url>

                        <c:url var="deleteUrl" value="/review">
                            <c:param name="view" value="delete"/>
                            <c:param name="id"
                                     value="${review.reviewId}"/>
                        </c:url>

                        <div class="d-flex gap-2">
                            <c:if test="${review.canEdit}">
                                <a href="${editUrl}" class="btn-save">
                                    <i class="bi bi-pencil-square me-1"></i>
                                    Sửa đánh giá
                                </a>
                            </c:if>

                            <a href="${deleteUrl}" class="btn-back">
                                Xóa đánh giá
                            </a>
                        </div>
                    </div>
                </div>
            </c:forEach>
        </c:otherwise>
    </c:choose>
</div>

<%@include file="/WEB-INF/include/footer.jsp"%>