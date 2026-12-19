<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
<div class="management-list-page">

<style>
    .staff-review-page {
        padding: 22px 0 45px;
    }

    .review-stat {
        background: #fff;
        border: 1px solid #e2e8f0;
        border-radius: 15px;
        padding: 20px 23px;
        height: 100%;
    }

    .review-stat span {
        color: #64748b;
        font-size: 13px;
    }

    .review-stat strong {
        display: block;
        font-size: 29px;
        color: #0f172a;
        margin-top: 5px;
    }

    .review-panel {
        background: #fff;
        border: 1px solid #e2e8f0;
        border-radius: 15px;
        overflow: hidden;
        margin-top: 24px;
    }

    .review-panel-head {
        padding: 20px 22px;
        border-bottom: 1px solid #e2e8f0;
    }

    .review-panel-head h5 {
        font-weight: 750;
        margin: 0;
    }

    .review-filter-bar {
        display: flex;
        flex-wrap: wrap;
        gap: 9px;
        padding: 14px 22px;
        border-bottom: 1px solid #e2e8f0;
    }

    .review-filter {
        border-radius: 9px;
        border: 1px solid #dbe3ed;
        background: #fff;
        color: #475569;
        text-decoration: none;
        padding: 7px 12px;
        font-size: 13px;
        font-weight: 650;
    }

    .review-filter:hover,
    .review-filter.active {
        color: #0d6efd;
        background: #eaf2ff;
        border-color: #93c5fd;
    }

    .review-compact th {
        background: #f8fafc;
        color: #64748b;
        font-size: 12px;
        text-transform: uppercase;
        font-weight: 700;
        white-space: nowrap;
    }

    .review-compact th,
    .review-compact td {
        padding: 15px 18px;
        vertical-align: middle;
    }

    .review-compact td {
        color: #334155;
    }

    .review-state {
        font-size: 12px;
        font-weight: 700;
        padding: 6px 9px;
        border-radius: 8px;
        white-space: nowrap;
    }

    .review-state.visible,
    .review-state.resolved {
        background: #dcfce7;
        color: #047857;
    }

    .review-state.hidden,
    .review-state.rejected {
        background: #f1f5f9;
        color: #64748b;
    }

    .review-state.pending {
        background: #fef3c7;
        color: #92400e;
    }

    .review-actions {
        display: flex;
        align-items: center;
        gap: 7px;
        justify-content: flex-end;
    }

    .review-icon-button {
        width: 35px;
        height: 35px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        border-radius: 9px;
        background: #fff;
        color: #2563eb;
        border: 1px solid #bfdbfe;
    }

    .review-icon-button:hover {
        background: #eff6ff;
    }

    .review-icon-button.danger {
        color: #dc2626;
        border-color: #fecaca;
    }

    .review-icon-button.danger:hover {
        background: #fff1f2;
    }

    .review-icon-button.success {
        color: #047857;
        border-color: #bbf7d0;
    }

    .review-icon-button.success:hover {
        background: #ecfdf5;
    }

    .review-description {
        white-space: pre-wrap;
        overflow-wrap: anywhere;
    }

    .review-photo {
        width: 105px;
        height: 105px;
        object-fit: cover;
        border-radius: 9px;
        border: 1px solid #e2e8f0;
    }

    .review-detail-box {
        background: #f8fafc;
        padding: 13px 15px;
        border-radius: 10px;
        border: 1px solid #e2e8f0;
        height: 100%;
    }

    .review-detail-box small {
        display: block;
        color: #64748b;
        margin-bottom: 4px;
    }

    .review-detail-box strong {
        color: #0f172a;
    }
</style>
<c:choose>
<c:when test="${param.screen eq 'detail' or param.screen eq 'report'}"><%@include file="/WEB-INF/review/staff-detail.jspf"%></c:when>
<c:otherwise>


<link rel="stylesheet"
      href="${pageContext.request.contextPath}/assets/css/oecs-list-standard.css?v=1">

<div class="container-fluid px-4 staff-review-page oe-list-standard">

    <!-- TIÊU ĐỀ -->

    <div class="oe-heading management-page-heading">
        <div>
            <h1>Quản lý đánh giá &amp; bình luận</h1>

            <p>
                Xem đánh giá của khách hàng.
                Chỉ Admin được ẩn hoặc hiện đánh giá.
            </p>
        </div>
    </div>

    <!-- THÔNG BÁO -->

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

    <!-- THỐNG KÊ ĐÁNH GIÁ -->

    <div class="row g-3 oe-stat-grid">

        <div class="col-md-4">
            <div class="review-stat">

                <span class="stat-title">
                    Tổng đánh giá
                </span>

                <span class="stat-icon blue">
                    <i class="bi bi-star" aria-hidden="true"></i>
                </span>

                <div class="stat-value">
                    <strong>
                        <c:out value="${allReviewCount}" default="0"/>
                    </strong>

                    <span>Đánh giá trong hệ thống</span>
                </div>
            </div>
        </div>

        <div class="col-md-4">
            <div class="review-stat">

                <span class="stat-title">
                    Đánh giá đang hiển thị
                </span>

                <span class="stat-icon green">
                    <i class="bi bi-eye" aria-hidden="true"></i>
                </span>

                <div class="stat-value">
                    <strong>
                        <c:out value="${visibleReviewCount}" default="0"/>
                    </strong>

                    <span class="oe-positive">
                        Đang hiển thị
                    </span>
                </div>
            </div>
        </div>

        <div class="col-md-4">
            <div class="review-stat">

                <span class="stat-title">
                    Đã ẩn
                </span>

                <span class="stat-icon red">
                    <i class="bi bi-eye-slash" aria-hidden="true"></i>
                </span>

                <div class="stat-value">
                    <strong>
                        <c:out value="${hiddenReviewCount}" default="0"/>
                    </strong>

                    <span class="oe-negative">
                        Đánh giá đã ẩn
                    </span>
                </div>
            </div>
        </div>

    </div>

    <!-- DANH SÁCH ĐÁNH GIÁ -->

    <section class="review-panel" id="reviews">

        <!-- BỘ LỌC -->

        <form class="management-filters"
              method="get"
              action="${pageContext.request.contextPath}/staff/reviews">
<input type="hidden"
                   name="reportStatus"
                   value="${reportStatusFilter}">
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" name="q" class="form-control" maxlength="150" value="<c:out value='${param.q}'/>" placeholder="Tìm sản phẩm, khách hàng, nội dung..." data-local-search="reviews"></span></label><label class="management-filter-field"><span>Trạng thái</span><select id="reviewsStatusFilter"
                        name="reviewStatus"
                        class="form-select">

                    <option value="all"
                            ${reviewStatusFilter eq 'all' ? 'selected' : ''}>

                        Tất cả
                    </option>

                    <option data-option-count="${visibleReviewCount}" value="visible"
                            ${reviewStatusFilter eq 'visible' ? 'selected' : ''}>

                        Đang hiển thị
                    </option>

                    <option data-option-count="${hiddenReviewCount}" value="hidden"
                            ${reviewStatusFilter eq 'hidden' ? 'selected' : ''}>

                        Đã ẩn
                    </option>

                </select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/staff/reviews"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>

        <!-- BẢNG ĐÁNH GIÁ -->

        <div class="table-responsive">

            <table class="table table-hover review-compact mb-0">

                <thead>
                    <tr>
                        <th>ID</th>
                        <th>Sản phẩm</th>
                        <th>Đánh giá</th>
                        <th>Trạng thái</th>
                        <th>Ngày đánh giá</th>
                        <th class="text-end">Thao tác</th>
                    </tr>
                </thead>

                <tbody>

                    <c:forEach items="${reviews}" var="review">

                        <tr data-filter-row="reviews" data-filter-text="<c:out value='${review.reviewId} ${review.productName} ${review.reviewerName} ${review.comment} ${review.skuCode}'/>">
                            <td>
                                #<c:out value="${review.reviewId}"/>
                            </td>

                            <td class="fw-semibold">
                                <c:out value="${review.productName}"/>
                            </td>

                            <td class="text-warning fw-bold text-nowrap">
                                <c:out value="${review.rating}"/>/5

                                <i class="bi bi-star-fill"></i>
                            </td>

                            <td>
                                <c:choose>

                                    <c:when test="${review.isHidden}">
                                        <span class="review-state hidden">
                                            Đã ẩn
                                        </span>
                                    </c:when>

                                    <c:otherwise>
                                        <span class="review-state visible">
                                            Đang hiển thị
                                        </span>
                                    </c:otherwise>

                                </c:choose>
                            </td>

                            <td class="text-nowrap">
                                <fmt:formatDate
                                    value="${review.createdAt}"
                                    pattern="dd/MM/yyyy HH:mm"/>
                            </td>

                            <td>
                                <div class="review-actions">

                                    <!-- XEM CHI TIẾT -->

                                    <a class="management-action" href="${pageContext.request.contextPath}/staff/reviews?reviewStatus=${reviewStatusFilter}&amp;reportStatus=${reportStatusFilter}&amp;screen=detail&amp;itemId=${review.reviewId}" title="Chi tiết đánh giá" aria-label="Chi tiết đánh giá" ><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Chi tiết đánh giá</span></a>

                                    <!-- ADMIN ẨN HOẶC HIỆN ĐÁNH GIÁ -->

                                    <c:if test="${sessionScope.loggedInUser.admin}">

                                        <form method="post"
                                              action="${pageContext.request.contextPath}/staff/reviews"
                                              class="m-0">

                                            <input type="hidden"
                                                   name="csrfToken"
                                                   value="${sessionScope.reviewCsrfToken}">

                                            <input type="hidden"
                                                   name="action"
                                                   value="visibility">

                                            <input type="hidden"
                                                   name="reviewId"
                                                   value="${review.reviewId}">

                                            <input type="hidden"
                                                   name="hidden"
                                                   value="${not review.isHidden}">

                                            <input type="hidden"
                                                   name="reviewStatus"
                                                   value="${reviewStatusFilter}">

                                            <input type="hidden"
                                                   name="reportStatus"
                                                   value="${reportStatusFilter}">

                                            <c:choose>

                                                <c:when test="${review.isHidden}">
                                                    <button type="submit"
                                                            title="Hiện lại"
                                                            class="review-icon-button success management-action" aria-label="Hiện lại"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Hiện lại</span></button>
                                                </c:when>

                                                <c:otherwise>
                                                    <button type="submit"
                                                            title="Ẩn đánh giá"
                                                            class="review-icon-button danger management-action management-action-danger" aria-label="Ẩn đánh giá"><i class="bi bi-eye-slash" aria-hidden="true"></i><span class="visually-hidden">Ẩn đánh giá</span></button>
                                                </c:otherwise>

                                            </c:choose>

                                        </form>

                                    </c:if>

                                </div>
                            </td>
                        </tr>

                    </c:forEach>

                    <c:if test="${empty reviews}">
                        <tr>
                            <td colspan="6"
                                class="text-center text-muted py-5">

                                Không có đánh giá phù hợp với bộ lọc.
                            </td>
                        </tr>
                    </c:if>

                </tbody>
            </table>

        </div>

    </section>

    <!-- MODAL CHI TIẾT ĐÁNH GIÁ -->



    <!-- DANH SÁCH BÁO CÁO ĐÁNH GIÁ -->

    <c:if test="${reviewReportsEnabled}">

        <section class="review-panel" id="reports">

            <div class="review-panel-head d-flex justify-content-between align-items-center gap-2">

                <h5>
                    <i class="bi bi-flag me-2 text-danger"></i>
                    Báo cáo đánh giá
                </h5>

                <small class="text-muted">
                    Hiển thị <c:out value="${reports.size()}"/> báo cáo
                </small>

            </div>

            <!-- BỘ LỌC BÁO CÁO -->

            <form class="review-filter-bar oe-filter-form"
                  method="get"
                  action="${pageContext.request.contextPath}/staff/reviews#reports">

                <input type="hidden"
                       name="reviewStatus"
                       value="${reviewStatusFilter}">

                <div class="oe-filter-field">

                    <label for="reportsStatusFilter">
                        Trạng thái
                    </label>

                    <select id="reportsStatusFilter"
                            name="reportStatus"
                            class="form-select">

                        <option value="all"
                                ${reportStatusFilter eq 'all' ? 'selected' : ''}>

                            Tất cả
                        </option>

                        <option value="pending"
                                ${reportStatusFilter eq 'pending' ? 'selected' : ''}>

                            Đang chờ
                        </option>

                        <option value="resolved"
                                ${reportStatusFilter eq 'resolved' ? 'selected' : ''}>

                            Đã xử lý
                        </option>

                        <option value="rejected"
                                ${reportStatusFilter eq 'rejected' ? 'selected' : ''}>

                            Đã từ chối
                        </option>

                    </select>

                </div>

                <button type="submit" class="btn oe-filter-submit">

                    <i class="bi bi-funnel"
                       aria-hidden="true"></i>

                    Lọc
                </button>

                <a class="btn oe-filter-reset"
                   href="${pageContext.request.contextPath}/staff/reviews?reviewStatus=${reviewStatusFilter}&amp;reportStatus=all#reports"
                   title="Đặt lại bộ lọc"
                   aria-label="Đặt lại bộ lọc">

                    <i class="bi bi-arrow-counterclockwise"
                       aria-hidden="true"></i>

                </a>

            </form>

            <!-- BẢNG BÁO CÁO -->

            <div class="table-responsive">

                <table class="table table-hover review-compact mb-0">

                    <thead>
                        <tr>
                            <th>ID</th>
                            <th>Sản phẩm</th>
                            <th>Trạng thái</th>
                            <th>Ngày báo cáo</th>
                            <th class="text-end">Thao tác</th>
                        </tr>
                    </thead>

                    <tbody>

                        <c:forEach items="${reports}" var="report">

                            <tr>

                                <td>
                                    #<c:out value="${report.reportId}"/>
                                </td>

                                <td class="fw-semibold">
                                    <c:out value="${report.productName}"/>
                                </td>

                                <td>
                                    <c:choose>

                                        <c:when test="${report.status eq 'PENDING'}">
                                            <span class="review-state pending">
                                                Đang chờ
                                            </span>
                                        </c:when>

                                        <c:when test="${report.status eq 'RESOLVED'}">
                                            <span class="review-state resolved">
                                                Đã xử lý
                                            </span>
                                        </c:when>

                                        <c:otherwise>
                                            <span class="review-state rejected">
                                                Đã từ chối
                                            </span>
                                        </c:otherwise>

                                    </c:choose>
                                </td>

                                <td class="text-nowrap">
                                    <fmt:formatDate
                                        value="${report.createdAt}"
                                        pattern="dd/MM/yyyy HH:mm"/>
                                </td>

                                <td>
                                    <div class="review-actions">

                                        <a class="management-action" href="${pageContext.request.contextPath}/staff/reviews?reviewStatus=${reviewStatusFilter}&amp;reportStatus=${reportStatusFilter}&amp;screen=report&amp;itemId=${report.reportId}" title="Chi tiết báo cáo đánh giá" aria-label="Chi tiết báo cáo đánh giá" ><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Chi tiết báo cáo đánh giá</span></a>

                                        <c:if test="${report.status eq 'PENDING'
                                                      and sessionScope.loggedInUser.admin}">

                                            <form method="post"
                                                  action="${pageContext.request.contextPath}/staff/reviews"
                                                  class="d-flex gap-2 m-0">

                                                <input type="hidden"
                                                       name="csrfToken"
                                                       value="${sessionScope.reviewCsrfToken}">

                                                <input type="hidden"
                                                       name="action"
                                                       value="resolveReport">

                                                <input type="hidden"
                                                       name="reportId"
                                                       value="${report.reportId}">

                                                <input type="hidden"
                                                       name="reviewStatus"
                                                       value="${reviewStatusFilter}">

                                                <input type="hidden"
                                                       name="reportStatus"
                                                       value="${reportStatusFilter}">

                                                <button type="submit"
                                                        name="decision"
                                                        value="HIDE"
                                                        title="Chấp nhận và ẩn"
                                                        class="review-icon-button danger management-action management-action-danger" aria-label="Chấp nhận và ẩn"><i class="bi bi-eye-slash" aria-hidden="true"></i><span class="visually-hidden">Chấp nhận và ẩn</span></button>

                                                <button type="submit"
                                                        name="decision"
                                                        value="DISMISS"
                                                        title="Từ chối báo cáo"
                                                        class="review-icon-button management-action management-action-danger" aria-label="Từ chối báo cáo"><i class="bi bi-x-lg" aria-hidden="true"></i><span class="visually-hidden">Từ chối báo cáo</span></button>

                                            </form>

                                        </c:if>

                                    </div>
                                </td>

                            </tr>

                        </c:forEach>

                        <c:if test="${empty reports}">

                            <tr>
                                <td colspan="5"
                                    class="text-center text-muted py-5">

                                    Không có báo cáo phù hợp với bộ lọc.
                                </td>
                            </tr>

                        </c:if>

                    </tbody>

                </table>

            </div>

        </section>

    </c:if>

    <!-- MODAL CHI TIẾT BÁO CÁO -->



</div>

</c:otherwise>
</c:choose>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp"%>