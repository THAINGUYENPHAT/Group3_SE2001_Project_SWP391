<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@include file="/WEB-INF/include/header.jsp" %>
<fmt:setLocale value="vi_VN"/>

<style>
    .return-detail {
        color: #263238;
    }

    .return-detail .page-description {
        color: #64748b;
        font-size: 14px;
    }

    .return-detail .detail-card {
        background: #fff;
        border: 1px solid #edf0f5;
        border-radius: 12px;
        padding: 24px;
        margin-bottom: 20px;
        box-shadow: 0 2px 8px rgba(0, 0, 0, .03);
    }

    .return-detail .section-title {
        font-size: 17px;
        font-weight: 700;
        margin-bottom: 20px;
        color: #263238;
    }

    .return-detail .info-item {
        background: #f8fafc;
        border: 1px solid #edf0f5;
        border-radius: 9px;
        padding: 14px;
        height: 100%;
        min-width: 0;
    }

    .return-detail .info-label {
        display: block;
        color: #64748b;
        font-size: 12px;
        font-weight: 600;
        margin-bottom: 8px;
    }

    .return-detail .info-value {
        font-size: 14px;
        font-weight: 600;
        overflow-wrap: anywhere;
    }

    .return-detail .status-badge {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        padding: 7px 12px;
        border-radius: 30px;
        font-size: 12px;
        font-weight: 600;
    }

    .return-detail .status-pending {
        background: #fff7df;
        color: #946200;
    }

    .return-detail .status-approved {
        background: #e4f8ec;
        color: #187744;
    }

    .return-detail .status-rejected {
        background: #ffebeb;
        color: #b42318;
    }

    .return-detail .table-custom {
        margin-bottom: 0;
    }

    .return-detail .table-custom thead th {
        background: #f8fafc;
        color: #64748b;
        font-size: 12px;
        font-weight: 700;
        padding: 14px;
        white-space: nowrap;
    }

    .return-detail .table-custom tbody td {
        padding: 14px;
        vertical-align: middle;
    }

    .return-detail .note-box {
        background: #f8fafc;
        border: 1px solid #edf0f5;
        border-radius: 9px;
        padding: 16px;
        overflow-wrap: anywhere;
        white-space: pre-wrap;
    }

    .return-detail .note-label {
        font-size: 12px;
        font-weight: 700;
        color: #64748b;
        margin-bottom: 8px;
    }

    .return-detail textarea {
        min-height: 120px;
        resize: vertical;
    }

    .return-detail .validation-error {
        display: none;
        color: #dc2626;
        font-size: 13px;
        margin-top: 8px;
        align-items: center;
        gap: 6px;
    }

    .return-detail .validation-error.show {
        display: flex;
    }

    .return-detail .action-card {
        border-top: 3px solid #2563eb;
    }

    .return-detail .contact-note {
        background: #edf6ff;
        border: 1px solid #cfe5ff;
        border-left: 4px solid #1677ff;
        border-radius: 9px;
        padding: 15px 18px;
        color: #24558a;
        font-size: 13px;
        line-height: 1.7;
    }

    /* Quality Control */

    .return-detail .qc-card {
        background: #f8fafc;
        border: 1px solid #dce4ee;
        border-radius: 10px;
        padding: 16px;
        margin-top: 14px;
        min-width: 280px;
        max-width: 450px;
    }

    .return-detail .qc-title {
        font-size: 14px;
        font-weight: 700;
        color: #263238;
    }

    .return-detail .qc-card .form-check-label {
        font-size: 13px;
        line-height: 1.5;
    }

    .return-detail .qc-card .btn {
        white-space: nowrap;
    }

    .return-detail .item-history-note {
        color: #64748b;
        font-size: 12px;
        line-height: 1.6;
        white-space: pre-wrap;
        overflow-wrap: anywhere;
        margin-top: 8px;
    }

    /* Notification */

    .return-detail .success-message,
    .return-detail .error-message {
        display: flex;
        align-items: center;
        gap: 12px;
        position: fixed;
        top: 90px;
        right: 28px;
        z-index: 9999;
        width: max-content;
        max-width: min(450px, calc(100vw - 32px));
        padding: 16px 20px;
        border-radius: 12px;
        font-size: 14px;
        font-weight: 600;
        line-height: 1.5;
        box-shadow: 0 10px 30px rgba(15, 23, 42, .15);
        animation: notification-in .3s ease-out;
    }

    .return-detail .success-message {
        color: #166534;
        background: #f0fdf4;
        border: 1px solid #86efac;
        border-left: 5px solid #22c55e;
    }

    .return-detail .error-message {
        color: #b91c1c;
        background: #fef2f2;
        border: 1px solid #fca5a5;
        border-left: 5px solid #ef4444;
    }

    .return-detail .notification-icon {
        flex-shrink: 0;
        display: flex;
        align-items: center;
        justify-content: center;
        width: 32px;
        height: 32px;
        border-radius: 50%;
        font-size: 18px;
        font-weight: 700;
    }

    .return-detail .success-message .notification-icon {
        background: #dcfce7;
        color: #15803d;
    }

    .return-detail .error-message .notification-icon {
        background: #fee2e2;
        color: #dc2626;
    }

    .return-detail .notification-hide {
        animation: notification-out .25s ease-in forwards;
        pointer-events: none;
    }

    @keyframes notification-in {
        from {
            opacity: 0;
            transform: translateX(20px);
        }

        to {
            opacity: 1;
            transform: translateX(0);
        }
    }

    @keyframes notification-out {
        to {
            opacity: 0;
            transform: translateX(20px);
        }
    }

    /* Review Modal */

    .return-detail .review-modal-overlay {
        position: fixed;
        inset: 0;
        z-index: 10000;
        display: none;
        align-items: center;
        justify-content: center;
        padding: 20px;
        background: rgba(15, 23, 42, .55);
        backdrop-filter: blur(3px);
    }

    .return-detail .review-modal-overlay.show {
        display: flex;
    }

    .return-detail .review-modal-box {
        width: 100%;
        max-width: 420px;
        padding: 28px;
        background: #fff;
        border: 1px solid #e5eaf1;
        border-radius: 18px;
        box-shadow: 0 24px 60px rgba(15, 23, 42, .22);
        text-align: center;
        animation: review-modal-in .2s ease-out;
    }

    .return-detail .review-modal-icon {
        width: 58px;
        height: 58px;
        margin: 0 auto 18px;
        display: flex;
        align-items: center;
        justify-content: center;
        border-radius: 50%;
        background: #e7f2ff;
        color: #1677ff;
        font-size: 27px;
    }

    .return-detail .review-modal-icon.reject {
        background: #fff1f2;
        color: #e53935;
    }

    .return-detail .review-modal-box h2 {
        margin: 0 0 10px;
        color: #10213b;
        font-size: 21px;
        font-weight: 700;
    }

    .return-detail .review-modal-box p {
        margin: 0;
        color: #71819a;
        font-size: 14px;
        line-height: 1.7;
    }

    .return-detail .review-modal-actions {
        display: flex;
        justify-content: center;
        gap: 12px;
        margin-top: 26px;
    }

    .return-detail .review-modal-btn {
        min-width: 120px;
        padding: 11px 18px;
        border-radius: 9px;
        font-size: 14px;
        font-weight: 600;
        cursor: pointer;
        transition: background .2s;
    }

    .return-detail .review-modal-btn:disabled {
        opacity: .65;
        cursor: not-allowed;
    }

    .return-detail .review-modal-btn-secondary {
        background: #f1f5f9;
        color: #334155;
        border: 1px solid #e2e8f0;
    }

    .return-detail .review-modal-btn-approve {
        background: #1677ff;
        color: #fff;
        border: 1px solid #1677ff;
    }

    .return-detail .review-modal-btn-reject {
        background: #e53935;
        color: #fff;
        border: 1px solid #e53935;
    }

    @keyframes review-modal-in {
        from {
            opacity: 0;
            transform: translateY(8px) scale(.98);
        }

        to {
            opacity: 1;
            transform: translateY(0) scale(1);
        }
    }

    @media (max-width: 600px) {
        .return-detail .detail-card {
            padding: 16px;
        }

        .return-detail .success-message,
        .return-detail .error-message {
            top: 82px;
            right: 12px;
            max-width: calc(100vw - 24px);
            padding: 12px 14px;
        }

        .return-detail .review-modal-box {
            padding: 24px 18px;
        }

        .return-detail .review-modal-actions {
            flex-direction: column-reverse;
        }

        .return-detail .review-modal-btn {
            width: 100%;
        }
    }
    .return-detail .return-products-table tbody td { vertical-align: top; padding: 14px; }
    .return-detail .return-products-table .item-history-note { margin-top: 8px; }
    .return-detail .return-product-heading { display:flex; align-items:flex-start; gap:12px; }
    .return-detail .return-product-photo { width:60px; height:60px; object-fit:contain; border:1px solid #e5eaf1; border-radius:8px; padding:4px; flex:none; background:#fff; }
    .return-detail .return-product-info { min-width:0; overflow-wrap:anywhere; }
    .return-detail .return-refund-summary { background:#f8fafc; border:1px solid #e2e8f0; border-radius:10px; padding:16px; margin-top:16px; }
    .return-detail .return-refund-summary .summary-line { display:flex; justify-content:space-between; gap:12px; flex-wrap:wrap; margin-bottom:8px; }
    .return-detail .return-refund-summary .summary-line:last-child { margin-bottom:0; }
</style>

<div class="return-detail container py-4">

    <%-- =========================================
         1. SUCCESS NOTIFICATION
         ========================================= --%>

    <c:if test="${not empty param.message}">

        <div class="success-message notification"
             role="status">

            <span class="notification-icon">✓</span>

            <span>
                <c:choose>
                    <c:when test="${param.message eq 'refundCreated'}">

                        Đã tạo bản ghi hoàn tiền.
                        Đang chờ xác nhận kết quả.

                    </c:when>


                    <c:when test="${param.message eq 'approved'}">

                        Yêu cầu trả hàng đã được chấp nhận.
                        Vui lòng liên hệ khách hàng để hướng dẫn
                        gửi lại sản phẩm.

                    </c:when>

                    <c:when test="${param.message eq 'rejected'}">

                        Yêu cầu trả hàng đã bị từ chối.
                        Lý do từ chối đã được lưu lại.

                    </c:when>

                    <c:when test="${param.message eq 'received'}">

                        Đã xác nhận nhận hàng.
                        Sản phẩm đang chờ kiểm tra chất lượng.

                    </c:when>

                    <c:when test="${param.message eq 'qcPassed'}">

                        Sản phẩm đã đạt kiểm tra chất lượng.
                        Hệ thống đã tự động tạo hồ sơ hoàn tiền.

                    </c:when>

                    <c:when test="${param.message eq 'qcFailed'}">

                        Đã lưu kết quả kiểm tra.
                        Sản phẩm không đạt QC,
                        không nhập kho và không hoàn tiền.

                    </c:when>

                    <c:otherwise>

                        Thao tác đã được thực hiện thành công.

                    </c:otherwise>

                </c:choose>
            </span>

        </div>

    </c:if>

    <%-- =========================================
         2. ERROR NOTIFICATION
         ========================================= --%>

    <c:if test="${not empty param.error}">

        <div class="error-message notification"
             role="alert">

            <span class="notification-icon">!</span>

            <span>

                <c:choose>

                    <c:when test="${param.error eq 'noteRequired'}">

                        Vui lòng nhập lý do từ chối yêu cầu.

                    </c:when>

                    <c:when test="${param.error eq 'alreadyReviewed'}">

                        Yêu cầu đã được xử lý trước đó.
                        Vui lòng tải lại trang.

                    </c:when>

                    <c:when test="${param.error eq 'invalid'}">

                        <c:choose>
                            <c:when test="${not empty returnValidationError}">
                                <c:out value="${returnValidationError}"/>
                            </c:when>
                            <c:otherwise>
                                Dữ liệu hoặc trạng thái xử lý không hợp lệ.
                                Vui lòng kiểm tra lại yêu cầu.
                            </c:otherwise>
                        </c:choose>

                    </c:when>

                    <c:when test="${param.error eq 'invalidAction'}">

                        Thao tác không hợp lệ.

                    </c:when>

                    <c:when test="${param.error eq 'system'}">

                        Không thể xử lý yêu cầu.
                        Vui lòng thử lại.

                    </c:when>

                    <c:otherwise>

                        Đã xảy ra lỗi khi xử lý yêu cầu.

                    </c:otherwise>

                </c:choose>

            </span>

        </div>

    </c:if>

    <%-- =========================================
         3. PAGE HEADER
         ========================================= --%>

    <div class="d-flex flex-column flex-md-row
         justify-content-between align-items-start
         align-items-md-center gap-3 mb-4">

        <div>

            <h3 class="fw-bold text-dark mb-1">

                <i class="bi bi-file-earmark-text
                   text-primary me-2"></i>

                Chi tiết yêu cầu trả hàng

            </h3>

            <p class="page-description mb-0">

                Kiểm tra thông tin, tiếp nhận sản phẩm
                và xử lý yêu cầu trả hàng của khách hàng.

            </p>

        </div>

        <a href="${pageContext.request.contextPath}/staff/return-exchange"
           class="btn btn-outline-secondary rounded-3 px-3 py-2">

            <i class="bi bi-arrow-left me-1"></i>

            Quay lại danh sách

        </a>

    </div>

    <c:choose>

        <c:when test="${not empty selectedRequest}">

            <%-- =========================================
                 4. REQUEST INFORMATION
                 ========================================= --%>

            <div class="detail-card">

                <div class="d-flex flex-column flex-sm-row
                     justify-content-between
                     align-items-sm-center gap-3 mb-4">

                    <div>

                        <h5 class="fw-bold mb-1">

                            Thông tin yêu cầu

                        </h5>

                        <span class="text-muted small">

                            Mã yêu cầu:

                            <strong class="text-primary">

                                #<c:out value="${selectedRequest.requestId}"/>

                            </strong>

                        </span>

                    </div>

                    <c:choose>

                        <c:when test="${selectedRequest.requestStatus eq 'PENDING'
                                        and sessionScope.loggedInUser.staff}">

                                <span class="status-badge status-pending">

                                    <i class="bi bi-clock-history"></i>

                                    Chờ xử lý

                                </span>

                        </c:when>
                        <c:when test="${selectedRequest.requestStatus eq 'PENDING'}">

                            <div class="alert alert-info rounded-3 mb-3">

                                <i class="bi bi-info-circle me-2"></i>

                                Yêu cầu đang chờ Staff chấp nhận
                                hoặc từ chối.

                                Admin có thể xem thông tin yêu cầu,
                                nhưng không thực hiện thao tác duyệt.

                            </div>

                        </c:when>
                        <c:when test="${selectedRequest.requestStatus eq 'APPROVED'}">

                            <span class="status-badge status-approved">

                                <i class="bi bi-check-circle-fill"></i>

                                Đã chấp nhận

                            </span>

                        </c:when>

                        <c:when test="${selectedRequest.requestStatus eq 'REJECTED'}">

                            <span class="status-badge status-rejected">

                                <i class="bi bi-x-circle-fill"></i>

                                Đã từ chối

                            </span>

                        </c:when>

                        <c:otherwise>

                            <span class="badge bg-secondary">

                                Không xác định

                            </span>

                        </c:otherwise>

                    </c:choose>

                </div>

                <div class="row g-3">

                    <%-- Order ID --%>

                    <div class="col-12 col-sm-6 col-lg-4">

                        <div class="info-item">

                            <span class="info-label">

                                MÃ ĐƠN HÀNG

                            </span>

                            <div class="info-value">

                                #<c:out value="${selectedRequest.orderId}"/>

                            </div>

                        </div>

                    </div>

                    <%-- Customer --%>

                    <div class="col-12 col-sm-6 col-lg-4">

                        <div class="info-item">

                            <span class="info-label">

                                KHÁCH HÀNG

                            </span>

                            <div class="info-value">

                                <i class="bi bi-person-circle
                                   text-secondary me-1"></i>

                                <c:out value="${selectedRequest.username}"/>

                            </div>

                        </div>

                    </div>

                    <%-- Recipient Name --%>

                    <div class="col-12 col-sm-6 col-lg-4">

                        <div class="info-item">

                            <span class="info-label">

                                TÊN NGƯỜI NHẬN

                            </span>

                            <div class="info-value">

                                <c:choose>

                                    <c:when test="${not empty selectedRequest.recipientName}">

                                        <c:out value="${selectedRequest.recipientName}"/>

                                    </c:when>

                                    <c:otherwise>

                                        <span class="text-muted">

                                            Chưa cập nhật

                                        </span>

                                    </c:otherwise>

                                </c:choose>

                            </div>

                        </div>

                    </div>

                    <%-- Phone --%>

                    <div class="col-12 col-sm-6 col-lg-4">

                        <div class="info-item">

                            <span class="info-label">

                                SỐ ĐIỆN THOẠI LIÊN HỆ

                            </span>

                            <div class="info-value">

                                <i class="bi bi-telephone
                                   text-secondary me-1"></i>

                                <c:choose>

                                    <c:when test="${not empty selectedRequest.phone}">

                                        <a href="tel:<c:out value='${selectedRequest.phone}'/>"
                                           class="text-decoration-none">

                                            <c:out value="${selectedRequest.phone}"/>

                                        </a>

                                    </c:when>

                                    <c:otherwise>

                                        <span class="text-muted">

                                            Chưa cập nhật

                                        </span>

                                    </c:otherwise>

                                </c:choose>

                            </div>

                        </div>

                    </div>

                    <%-- Created At --%>

                    <div class="col-12 col-sm-6 col-lg-4">

                        <div class="info-item">

                            <span class="info-label">

                                NGÀY GỬI YÊU CẦU

                            </span>

                            <div class="info-value">

                                <i class="bi bi-calendar3
                                   text-secondary me-1"></i>

                                <fmt:formatDate
                                    value="${selectedRequest.createdAt}"
                                    pattern="dd/MM/yyyy HH:mm"/>

                            </div>

                        </div>

                    </div>

                    <%-- Reviewed At --%>

                    <c:if test="${not empty selectedRequest.reviewedAt}">

                        <div class="col-12 col-sm-6 col-lg-4">

                            <div class="info-item">

                                <span class="info-label">

                                    THỜI GIAN DUYỆT

                                </span>

                                <div class="info-value">

                                    <i class="bi bi-calendar-check
                                       text-secondary me-1"></i>

                                    <fmt:formatDate
                                        value="${selectedRequest.reviewedAt}"
                                        pattern="dd/MM/yyyy HH:mm"/>

                                </div>

                            </div>

                        </div>

                    </c:if>

                    <%-- Shipping Address --%>

                    <div class="col-12">

                        <div class="info-item">

                            <span class="info-label">

                                ĐỊA CHỈ GIAO HÀNG

                            </span>

                            <div class="info-value">

                                <i class="bi bi-geo-alt
                                   text-secondary me-1"></i>

                                <c:choose>

                                    <c:when test="${not empty selectedRequest.shippingAddress}">

                                        <c:out value="${selectedRequest.shippingAddress}"/>

                                    </c:when>

                                    <c:otherwise>

                                        <span class="text-muted">

                                            Chưa có địa chỉ giao hàng.

                                        </span>

                                    </c:otherwise>

                                </c:choose>

                            </div>

                        </div>

                    </div>

                </div>

                <hr class="my-4">

                <%-- Customer Reason --%>

                <div class="mb-3">

                    <div class="note-label">

                        <i class="bi bi-chat-left-text me-1"></i>

                        LÝ DO KHÁCH HÀNG TRẢ HÀNG

                    </div>

                    <div class="note-box"><c:out value="${selectedRequest.reason}"/></div>

                </div>

                <%-- Staff Note --%>

                <c:if test="${not empty selectedRequest.staffNote}">

                    <div>

                        <div class="note-label">

                            <i class="bi bi-person-check me-1"></i>

                            GHI CHÚ CỦA STAFF

                        </div>

                        <div class="note-box"><c:out value="${selectedRequest.staffNote}"/></div>

                    </div>

                </c:if>

            </div>

            <c:if test="${selectedRequest.requestStatus eq 'APPROVED'}">
                <div class="contact-note mb-4">
                    <i class="bi bi-info-circle-fill me-2"></i>
                    Xác nhận đã nhận đủ hàng trước khi QC. Khi đạt QC, hệ thống tự tạo hồ sơ hoàn tiền;
                    chỉ nhập kho nếu hàng còn đủ điều kiện bán lại.
                </div>
            </c:if>

            <%-- =========================================
                 6. RETURN PRODUCT LIST
                 ========================================= --%>

            <div class="detail-card">

                <div class="d-flex align-items-center
                     justify-content-between gap-3 mb-3">

                    <h5 class="fw-bold mb-0">

                        Sản phẩm yêu cầu trả

                    </h5>

                    <span class="badge bg-light
                          text-secondary border
                          rounded-pill px-3 py-2">

                        <i class="bi bi-box-seam me-1"></i>

                        Danh sách sản phẩm

                    </span>

                </div>

                <div class="table-responsive">

                    <table class="table table-custom align-middle return-products-table">

                        <thead>

                            <tr>

                                <th>SẢN PHẨM</th>
                                <th>MÃ SKU</th>
                                <th class="text-end">GIÁ MUA</th>

                            </tr>

                        </thead>

                        <c:set var="requestTotal" value="${0}"/>

                        <tbody>

                            <c:forEach var="item"
                                       items="${requestItems}">

                                <c:set var="lineTotal"
                                       value="${item.price * item.quantity}"/>

                                <c:set var="requestTotal"
                                       value="${requestTotal + lineTotal}"/>

                                <tr>

                                    <%-- Product Information --%>

                                    <td>

                                        <div class="return-product-heading">
                                            <c:choose>
                                                <c:when test="${not empty item.imageUrl}">
                                                    <img class="return-product-photo" src="${pageContext.request.contextPath}/<c:out value='${item.imageUrl}'/>" alt="" loading="lazy">
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="return-product-photo d-flex align-items-center justify-content-center text-muted"><i class="bi bi-box-seam fs-4"></i></span>
                                                </c:otherwise>
                                            </c:choose>
                                            <div class="return-product-info">
                                                <div class="fw-semibold text-dark"><c:out value="${item.productName}"/></div>
                                                <div class="small text-muted mt-1">
                                                    <c:choose>
                                                        <c:when test="${not empty item.variantLabel}"><c:out value="${item.variantLabel}"/></c:when>
                                                        <c:otherwise>Chưa có thông tin thuộc tính phiên bản.</c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </div>
                                        </div>

                                        <%-- Product Return Status --%>

                                        <div class="mt-2">

                                            <c:choose>

                                                <c:when test="${item.itemStatus eq 'PENDING'}">

                                                    <span class="badge bg-warning text-dark">

                                                        <i class="bi bi-clock me-1"></i>

                                                        Chờ duyệt

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'APPROVED'
                                                                or item.itemStatus eq 'WAITING_CUSTOMER_SHIP'}">

                                                        <span class="badge bg-info text-dark">

                                                            <i class="bi bi-truck me-1"></i>

                                                            Chờ khách gửi hàng

                                                        </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'RECEIVED_PENDING_QC'}">

                                                    <span class="badge bg-primary">

                                                        <i class="bi bi-box-seam me-1"></i>

                                                        Đã nhận - Chờ QC

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'REFUND_PENDING'}">

                                                    <span class="badge bg-success">

                                                        <i class="bi bi-check-circle me-1"></i>

                                                        Đạt QC - Chờ hoàn tiền

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'QC_FAILED'}">

                                                    <span class="badge bg-danger">

                                                        <i class="bi bi-x-circle me-1"></i>

                                                        Không đạt QC

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'REFUND_DONE'}">

                                                    <span class="badge bg-success">

                                                        <i class="bi bi-cash-coin me-1"></i>

                                                        Đã hoàn tiền

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'REFUND_FAILED'}">

                                                    <span class="badge bg-warning text-dark">

                                                        <i class="bi bi-exclamation-circle me-1"></i>

                                                        Hoàn tiền thất bại

                                                    </span>

                                                </c:when>

                                                <c:when test="${item.itemStatus eq 'REJECTED'}">

                                                    <span class="badge bg-danger">

                                                        Đã từ chối

                                                    </span>

                                                </c:when>

                                                <c:otherwise>

                                                    <span class="badge bg-secondary">

                                                        <c:choose>

                                                            <c:when test="${not empty item.itemStatus}">

                                                                <c:out value="${item.itemStatus}"/>

                                                            </c:when>

                                                            <c:otherwise>

                                                                Không xác định

                                                            </c:otherwise>

                                                        </c:choose>

                                                    </span>

                                                </c:otherwise>

                                            </c:choose>

                                        </div>

                                        <c:if test="${not empty item.updatedAt}">
                                            <div class="small text-muted mt-1">Cập nhật: <fmt:formatDate value="${item.updatedAt}" pattern="dd/MM/yyyy HH:mm"/></div>
                                        </c:if>

                                        <%-- Hide redundant automatic submission note; keep actual processing notes. --%>
                                        <c:if test="${not empty item.latestNote and item.itemStatus ne 'PENDING'}">
                                            <div class="item-history-note"><i class="bi bi-chat-left-text me-1"></i> <c:out value="${item.latestNote}"/></div>
                                        </c:if>

                                        <%-- =================================
                                             RECEIVE RETURN PRODUCT
                                             ================================= --%>

                                        <c:if test="${selectedRequest.requestStatus eq 'APPROVED'
                                                      and sessionScope.loggedInUser.staff
                                                      and (item.itemStatus eq 'APPROVED'
                                                      or item.itemStatus eq 'WAITING_CUSTOMER_SHIP')}">

                                              <form method="post"
                                                    action="${pageContext.request.contextPath}/staff/return-exchange"
                                                    class="mt-3"
                                                    onsubmit="return confirmReceiveProduct(this);">

                                                  <input type="hidden"
                                                         name="action"
                                                         value="receive">

                                                  <input type="hidden"
                                                         name="id"
                                                         value="${selectedRequest.requestId}">

                                                  <input type="hidden"
                                                         name="requestProductId"
                                                         value="${item.requestProductId}">

                                                  <input type="hidden"
                                                         name="csrfToken"
                                                         value="<c:out value='${sessionScope.returnCsrfToken}'/>">

                                                  <button type="submit"
                                                          class="btn btn-sm btn-outline-primary">

                                                      <i class="bi bi-box-arrow-in-down me-1"></i>

                                                      Xác nhận đã nhận hàng

                                                  </button>

                                              </form>

                                        </c:if>

                                        <%-- =================================
                                             QUALITY CONTROL FORM
                                             ================================= --%>

                                        <c:if test="${selectedRequest.requestStatus eq 'APPROVED'
                                                      and sessionScope.loggedInUser.staff
                                                      and item.itemStatus eq 'RECEIVED_PENDING_QC'}">

                                              <form method="post"
                                                    action="${pageContext.request.contextPath}/staff/return-exchange"
                                                    class="qc-card qc-form"
                                                    onsubmit="return validateQCForm(event, this);">

                                                  <input type="hidden"
                                                         name="id"
                                                         value="${selectedRequest.requestId}">

                                                  <input type="hidden"
                                                         name="requestProductId"
                                                         value="${item.requestProductId}">

                                                  <input type="hidden"
                                                         name="csrfToken"
                                                         value="<c:out value='${sessionScope.returnCsrfToken}'/>">

                                                  <input type="hidden"
                                                         name="action"
                                                         class="qc-action">

                                                  <div class="qc-title mb-3">

                                                      <i class="bi bi-clipboard-check
                                                         text-primary me-1"></i>

                                                      Kiểm tra chất lượng

                                                  </div>

                                                  <div class="form-check mb-3">

                                                      <input type="checkbox"
                                                             name="restock"
                                                             value="true"
                                                             class="form-check-input restock-checkbox"
                                                             id="restock-${item.requestProductId}">

                                                      <label class="form-check-label"
                                                             for="restock-${item.requestProductId}">

                                                          Sản phẩm đủ chất lượng
                                                          để nhập lại kho bán

                                                      </label>

                                                  </div>

                                                  <div class="text-muted small mb-3">

                                                      <i class="bi bi-info-circle me-1"></i>

                                                      Chỉ chọn nhập kho nếu
                                                      toàn bộ số lượng sản phẩm
                                                      trả lại còn đủ điều kiện
                                                      kinh doanh.

                                                  </div>

                                                  <div class="mb-3">
                                                      <label class="form-label"
                                                             for="qcNote-${item.requestProductId}">
                                                          Ghi chú kiểm tra chất lượng
                                                      </label>
                                                      <textarea name="qcNote"
                                                                id="qcNote-${item.requestProductId}"
                                                                class="form-control qc-note"
                                                                rows="3" maxlength="900" required
                                                                placeholder="Ghi kết quả kiểm tra SKU, tình trạng sản phẩm và lý do chấp nhận hoặc từ chối."></textarea>
                                                      <div class="form-text">Bắt buộc, tối đa 900 ký tự.</div>
                                                  </div>

                                                  <div class="validation-error qc-error"
                                                       role="alert">

                                                      <i class="bi bi-exclamation-circle-fill"></i>

                                                      <span class="qc-error-text"></span>

                                                  </div>

                                                  <div class="d-flex gap-2 flex-wrap mt-3">

                                                      <button type="submit"
                                                              data-qc-action="qcPass"
                                                              class="btn btn-success btn-sm">

                                                          <i class="bi bi-check-circle me-1"></i>

                                                          QC Pass

                                                      </button>

                                                      <button type="submit"
                                                              data-qc-action="qcFail"
                                                              class="btn btn-outline-danger btn-sm">

                                                          <i class="bi bi-x-circle me-1"></i>

                                                          QC Fail

                                                      </button>

                                                  </div>

                                              </form>

                                        </c:if>

                                        <%-- Refund: view only, except recovery for old QC records --%>
                                        <c:choose>
                                            <c:when test="${not empty item.refundId}">
                                                <div class="qc-card mt-3">
                                                    <div class="qc-title mb-2">
                                                        <i class="bi bi-wallet2 me-1"></i>
                                                        Hồ sơ hoàn tiền
                                                    </div>
                                                    <div class="small d-flex justify-content-between gap-2 mb-1"><span>Giá trị hàng trả</span><span><fmt:formatNumber value="${item.returnGross}" maxFractionDigits="0"/> đ</span></div>
                                                    <div class="small d-flex justify-content-between gap-2 mb-1"><span>Giảm giá phân bổ</span><span><fmt:formatNumber value="${item.allocatedDiscount}" maxFractionDigits="0"/> đ</span></div>
                                                    <div class="small d-flex justify-content-between gap-2 mb-2"><span>Hoàn phí giao hàng ban đầu</span><span><fmt:formatNumber value="${item.originalShippingRefund}" maxFractionDigits="0"/> đ</span></div>
                                                    <div class="text-muted small mb-2">Phần phí giao hàng được xác định từ toàn bộ hồ sơ của đơn; tổng tiền hoàn đã lưu là số tiền chính thức.</div>
                                                    <div class="d-flex align-items-center justify-content-between gap-2 mb-2">
                                                        <span class="text-muted small">Số tiền hoàn</span>
                                                        <strong class="text-success fs-5 text-nowrap">
                                                            <fmt:formatNumber value="${item.storedRefundAmount}" maxFractionDigits="0"/> đ
                                                        </strong>
                                                    </div>
                                                    <c:choose>
                                                        <c:when test="${item.refundStatus eq 'SUCCESS'}">
                                                            <span class="badge bg-success">Thành công</span>
                                                        </c:when>
                                                        <c:when test="${item.refundStatus eq 'FAILED'}">
                                                            <span class="badge bg-danger">Thất bại</span>
                                                        </c:when>
                                                        <c:when test="${item.refundStatus eq 'PROCESSING'}">
                                                            <span class="badge bg-info text-dark">Đang hoàn tiền</span>
                                                        </c:when>
                                                        <c:when test="${item.refundStatus eq 'PENDING'}">
                                                            <span class="badge bg-warning text-dark">Chờ hoàn tiền</span>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <span class="badge bg-secondary">Không xác định</span>
                                                        </c:otherwise>
                                                    </c:choose>
                                                    <div class="mt-3">
                                                        <a class="btn btn-outline-primary btn-sm"
                                                           href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;refundId=${item.refundId}">
                                                            <i class="bi bi-wallet2 me-1"></i>
                                                            Xem hồ sơ hoàn tiền
                                                        </a>
                                                    </div>
                                                </div>
                                            </c:when>
                                            <c:when test="${selectedRequest.requestStatus eq 'APPROVED' and item.itemStatus eq 'REFUND_PENDING'}">
                                                <div class="qc-card mt-3">
                                                    <div class="text-warning small mb-2">Sản phẩm đã đạt QC nhưng chưa có hồ sơ hoàn tiền.</div>
                                                    <c:choose>
                                                        <c:when test="${not empty item.refundCalculationError}">
                                                            <div class="text-danger small"><c:out value="${item.refundCalculationError}"/></div>
                                                        </c:when>
                                                        <c:when test="${sessionScope.loggedInUser.staff}">
                                                            <form method="post" action="${pageContext.request.contextPath}/staff/return-exchange"
                                                                  onsubmit="return confirm('Xác nhận tạo bổ sung hồ sơ hoàn tiền?');">
                                                                <input type="hidden" name="action" value="createRefund">
                                                                <input type="hidden" name="id" value="${selectedRequest.requestId}">
                                                                <input type="hidden" name="requestProductId" value="${item.requestProductId}">
                                                                <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.returnCsrfToken}'/>">
                                                                <button type="submit" class="btn btn-outline-primary btn-sm">Tạo bổ sung hồ sơ</button>
                                                            </form>
                                                        </c:when>
                                                        <c:otherwise>
                                                            <div class="text-muted small">Cần Staff kiểm tra hồ sơ.</div>
                                                        </c:otherwise>
                                                    </c:choose>
                                                </div>
                                            </c:when>
                                        </c:choose>

                                        <%-- QC Failed Information --%>

                                        <c:if test="${item.itemStatus eq 'QC_FAILED'}">

                                            <div class="small text-danger mt-2">

                                                <i class="bi bi-info-circle me-1"></i>

                                                Sản phẩm không đủ điều kiện
                                                hoàn tiền và không được nhập kho.

                                            </div>

                                        </c:if>

                                    </td>

                                    <%-- SKU Code --%>

                                    <td>

                                        <span class="badge bg-light
                                              text-secondary border">

                                            <c:out value="${item.originalSkuCode}"/>

                                        </span>

                                    </td>

                                    <%-- Line Total --%>

                                    <td class="text-end
                                        fw-semibold
                                        text-nowrap">

                                        <fmt:formatNumber value="${lineTotal}" maxFractionDigits="0"/> đ

                                    </td>

                                </tr>

                            </c:forEach>

                            <%-- Empty Product List --%>

                            <c:if test="${empty requestItems}">

                                <tr>

                                    <td colspan="3"
                                        class="text-center
                                        text-muted py-4">

                                        <i class="bi bi-inbox
                                           fs-3 d-block mb-2"></i>

                                        Không có sản phẩm
                                        trong yêu cầu trả hàng.

                                    </td>

                                </tr>

                            </c:if>

                        </tbody>

                        <%-- Return Product Total --%>

                        <c:if test="${not empty requestItems}">

                            <tfoot>

                                <tr>

                                    <td colspan="2"
                                        class="text-end fw-bold py-3">

                                        Tổng giá trị hàng yêu cầu trả:

                                    </td>

                                    <td class="text-end fw-bold
                                        text-primary fs-5
                                        text-nowrap py-3">

                                        <fmt:formatNumber
                                            value="${requestTotal}"
                                            maxFractionDigits="0"/> đ

                                    </td>

                                </tr>

                            </tfoot>

                        </c:if>

                    </table>

                </div>

                <p class="text-muted small mt-3 mb-0">

                    <i class="bi bi-info-circle me-1"></i>

                    Giá mua tại thời điểm đặt hàng, trước khi phân bổ voucher.
                    Số tiền hoàn chính thức được xác định khi sản phẩm đạt QC.

                </p>

                <c:if test="${not empty requestItems and not empty staffRefundSummary}">
                    <div class="return-refund-summary">
                        <h6 class="fw-bold mb-3"><i class="bi bi-wallet2 me-2"></i>Chi tiết hoàn tiền</h6>
                        <c:if test="${staffRefundSummary.hasPendingEstimate}">
                            <c:choose>
                                <c:when test="${staffRefundSummary.estimatedRefundTotal ne null}">
                                    <div class="small text-muted mb-2">Các sản phẩm chưa được tạo hồ sơ hoàn tiền (giả sử đủ điều kiện QC):</div>
                                    <div class="summary-line"><span>Giá trị hàng còn chờ xác định</span><strong><fmt:formatNumber value="${staffRefundSummary.pendingEstimateGross}" maxFractionDigits="0"/> ₫</strong></div>
                                    <div class="summary-line"><span>Giảm giá phân bổ dự kiến</span><strong>−<fmt:formatNumber value="${staffRefundSummary.pendingEstimateDiscount}" maxFractionDigits="0"/> ₫</strong></div>
                                    <div class="summary-line"><span>Hoàn phí giao hàng ban đầu dự kiến</span><strong><fmt:formatNumber value="${staffRefundSummary.pendingEstimateShipping}" maxFractionDigits="0"/> ₫</strong></div>
                                    <div class="summary-line border-top pt-2"><strong>Tổng tiền hoàn dự kiến của yêu cầu</strong><strong class="text-primary fs-5"><fmt:formatNumber value="${staffRefundSummary.estimatedRefundTotal}" maxFractionDigits="0"/> ₫</strong></div>
                                    <p class="small text-muted">Bao gồm khoản đã ghi nhận và phần còn dự kiến; có thể thay đổi theo QC và các yêu cầu trả khác.</p>
                                </c:when>
                                <c:otherwise><p class="small text-muted">Chưa xác định được tiền hoàn dự kiến. Vui lòng kiểm tra dữ liệu đơn hàng và các hồ sơ hoàn trước đó.</p></c:otherwise>
                            </c:choose>
                        </c:if>
                        <div class="summary-line"><span>Đã ghi nhận hoàn tiền</span><strong><fmt:formatNumber value="${staffRefundSummary.allocatedRefundTotal}" maxFractionDigits="0"/> ₫</strong></div>
                        <div class="summary-line"><span>Chưa hoàn thành công</span><strong><fmt:formatNumber value="${staffRefundSummary.unpaidAllocatedTotal}" maxFractionDigits="0"/> ₫</strong></div>
                        <div class="summary-line"><span>Đã hoàn thành công</span><strong class="text-success"><fmt:formatNumber value="${staffRefundSummary.paidRefundTotal}" maxFractionDigits="0"/> ₫</strong></div>
                        <div class="small text-muted border-top pt-2 mt-2">Phí gửi hàng trả về: cửa hàng chịu nếu lỗi thuộc về sản phẩm hoặc cửa hàng; khách hàng chịu nếu lỗi thuộc về khách hàng. Khoản phí này xử lý riêng.</div>
                    </div>
                </c:if>

            </div>

            <%-- =========================================
                 7. REVIEW RETURN REQUEST
                 ========================================= --%>

            <div class="detail-card action-card">

                <h5 class="section-title">

                    <i class="bi bi-clipboard-check
                       text-primary me-2"></i>

                    Xử lý yêu cầu trả hàng

                </h5>

                <c:choose>

                    <c:when test="${selectedRequest.requestStatus eq 'PENDING' and sessionScope.loggedInUser.staff}">
                        <form method="post"
                              action="${pageContext.request.contextPath}/staff/return-exchange"
                              id="reviewForm">

                            <input type="hidden"
                                   name="csrfToken"
                                   value="<c:out value='${sessionScope.returnCsrfToken}'/>">

                            <input type="hidden"
                                   name="id"
                                   value="${selectedRequest.requestId}">

                            <input type="hidden"
                                   name="action"
                                   id="reviewAction">

                            <div class="mb-3">

                                <label for="staffNote"
                                       class="form-label fw-semibold">

                                    Ghi chú (bắt buộc khi từ chối)

                                </label>

                                <textarea
                                    id="staffNote"
                                    name="staffNote"
                                    class="form-control rounded-3"
                                    maxlength="1000"
                                    placeholder="Nhập hướng dẫn xử lý hoặc lý do từ chối..."></textarea>

                                <div id="noteError"
                                     class="validation-error">

                                    <i class="bi bi-exclamation-circle-fill"></i>

                                    <span id="noteErrorText">

                                        Vui lòng nhập lý do từ chối.

                                    </span>

                                </div>


                            </div>

                            <div class="d-flex flex-column
                                 flex-sm-row flex-wrap gap-2">

                                <button type="button"
                                        class="btn btn-success
                                        rounded-3 px-4 py-2"
                                        onclick="showReviewModal('approve')">

                                    <i class="bi bi-check-circle me-1"></i>

                                    Chấp nhận

                                </button>

                                <button type="button"
                                        class="btn btn-danger
                                        rounded-3 px-4 py-2"
                                        onclick="showReviewModal('reject')">

                                    <i class="bi bi-x-circle me-1"></i>

                                    Từ chối

                                </button>

                                <a class="btn btn-outline-secondary
                                   rounded-3 px-4 py-2"
                                   href="${pageContext.request.contextPath}/staff/return-exchange">

                                    <i class="bi bi-arrow-left me-1"></i>

                                    Quay lại danh sách

                                </a>

                            </div>

                        </form>

                    </c:when>

                    <c:when test="${selectedRequest.requestStatus eq 'PENDING'}">
                        <p class="text-muted mb-0">Yêu cầu đang chờ Staff xử lý.</p>
                    </c:when>

                    <%-- Reviewed Request --%>

                    <c:otherwise>

                        <c:choose>

                            <c:when test="${selectedRequest.requestStatus eq 'APPROVED'}">

                                <div class="alert alert-success
                                     border-0 rounded-3 mb-3">

                                    <div class="fw-bold mb-1">

                                        <i class="bi bi-check-circle-fill me-2"></i>

                                        Yêu cầu đã được chấp nhận

                                    </div>

                                    Staff đã chấp nhận yêu cầu
                                    trả hàng này.

                                    <div class="mt-2">

                                        Vui lòng tiếp tục theo dõi
                                        trạng thái của từng sản phẩm
                                        trong danh sách phía trên.

                                    </div>

                                    <div class="mt-2">

                                        Các thao tác nhận hàng và
                                        kiểm tra chất lượng sẽ
                                        xuất hiện theo trạng thái
                                        hiện tại của sản phẩm.

                                    </div>

                                </div>

                            </c:when>

                            <c:when test="${selectedRequest.requestStatus eq 'REJECTED'}">

                                <div class="alert alert-danger
                                     border-0 rounded-3 mb-3">

                                    <div class="fw-bold mb-1">

                                        <i class="bi bi-x-circle-fill me-2"></i>

                                        Yêu cầu đã bị từ chối

                                    </div>

                                    Yêu cầu đã được Staff từ chối.
                                    Khách hàng có thể xem lý do
                                    trong phần ghi chú xử lý.

                                </div>

                            </c:when>

                            <c:otherwise>

                                <div class="alert alert-secondary
                                     border-0 rounded-3 mb-3">

                                    Trạng thái yêu cầu không hợp lệ.
                                    Vui lòng kiểm tra lại dữ liệu.

                                </div>

                            </c:otherwise>

                        </c:choose>

                        <a class="btn btn-outline-secondary
                           rounded-3 px-4 py-2"
                           href="${pageContext.request.contextPath}/staff/return-exchange">

                            <i class="bi bi-arrow-left me-1"></i>

                            Quay lại danh sách

                        </a>

                    </c:otherwise>

                </c:choose>

            </div>

        </c:when>

        <%-- =========================================
             8. REQUEST NOT FOUND
             ========================================= --%>

        <c:otherwise>

            <div class="detail-card text-center py-5">

                <i class="bi bi-file-earmark-x
                   display-4 text-secondary
                   d-block mb-3"></i>

                <h5 class="fw-bold">

                    Không tìm thấy yêu cầu trả hàng

                </h5>

                <p class="text-muted mb-4">

                    Yêu cầu không tồn tại hoặc
                    không thể truy cập.

                </p>

                <a class="btn btn-primary rounded-3 px-4"
                   href="${pageContext.request.contextPath}/staff/return-exchange">

                    <i class="bi bi-arrow-left me-1"></i>

                    Quay lại danh sách

                </a>

            </div>

        </c:otherwise>

    </c:choose>

    <%-- =========================================
         9. REVIEW CONFIRMATION MODAL
         ========================================= --%>

    <div id="reviewModal"
         class="review-modal-overlay"
         role="dialog"
         aria-modal="true"
         aria-labelledby="reviewModalTitle">

        <div class="review-modal-box">

            <div id="reviewModalIcon"
                 class="review-modal-icon">

                <i class="bi bi-check-circle-fill"></i>

            </div>

            <h2 id="reviewModalTitle">

                Xác nhận xử lý yêu cầu

            </h2>

            <p id="reviewModalMessage">

                Bạn có chắc chắn muốn thực hiện thao tác này không?

            </p>

            <div class="review-modal-actions">

                <button type="button"
                        class="review-modal-btn
                        review-modal-btn-secondary"
                        onclick="closeReviewModal()">

                    Hủy bỏ

                </button>

                <button type="button"
                        id="confirmReviewButton"
                        class="review-modal-btn
                        review-modal-btn-approve"
                        onclick="confirmReview()">

                    Xác nhận

                </button>

            </div>

        </div>

    </div>

</div>

<script>

    // =========================================
    // 1. REVIEW REQUEST MODAL
    // =========================================

    let reviewAction = null;

    function validateReviewNote(action) {

        const note = document.getElementById("staffNote");
        const error = document.getElementById("noteError");
        const errorText = document.getElementById("noteErrorText");

        if (!note) {
            return false;
        }

        const value = note.value.trim();

        let message = "";

        if (action === "reject" && value === "") {

            message = "Vui lòng nhập lý do từ chối.";

        } else if (value.length > 1000) {

            message = "Ghi chú không được vượt quá 1000 ký tự.";
        }

        if (message !== "") {

            if (errorText) {
                errorText.textContent = message;
            }

            if (error) {
                error.classList.add("show");
            }

            note.focus();

            return false;
        }

        if (error) {
            error.classList.remove("show");
        }

        return true;
    }

    function showReviewModal(action) {

        if (action !== "approve" && action !== "reject") {
            return;
        }

        const form = document.getElementById("reviewForm");

        if (!form) {
            return;
        }

        if (form.dataset.submitting === "true") {
            return;
        }

        if (!validateReviewNote(action)) {
            return;
        }

        reviewAction = action;

        const modal = document.getElementById("reviewModal");

        const icon = document.getElementById("reviewModalIcon");

        const title = document.getElementById("reviewModalTitle");

        const message = document.getElementById("reviewModalMessage");

        const confirmButton =
                document.getElementById("confirmReviewButton");

        confirmButton.disabled = false;

        if (action === "approve") {

            icon.className = "review-modal-icon";

            icon.innerHTML =
                    '<i class="bi bi-check-circle-fill"></i>';

            title.textContent =
                    "Xác nhận chấp nhận yêu cầu trả hàng";

            message.textContent =
                    "Bạn có chắc chắn muốn chấp nhận "
                    + "yêu cầu trả hàng này không? "
                    + "Sau khi chấp nhận, sản phẩm sẽ được "
                    + "chuyển sang chờ khách gửi hàng. "
                    + "Hệ thống chưa thực hiện nhập kho "
                    + "hoặc hoàn tiền.";

            confirmButton.className =
                    "review-modal-btn review-modal-btn-approve";

            confirmButton.textContent = "Chấp nhận";

        } else {

            icon.className = "review-modal-icon reject";

            icon.innerHTML =
                    '<i class="bi bi-exclamation-triangle-fill"></i>';

            title.textContent =
                    "Xác nhận từ chối yêu cầu trả hàng";

            message.textContent =
                    "Bạn có chắc chắn muốn từ chối "
                    + "yêu cầu này không? "
                    + "Vui lòng kiểm tra lý do từ chối.";

            confirmButton.className =
                    "review-modal-btn review-modal-btn-reject";

            confirmButton.textContent = "Từ chối";
        }

        modal.classList.add("show");

        confirmButton.focus();
    }

    function closeReviewModal() {

        const modal = document.getElementById("reviewModal");

        const form = document.getElementById("reviewForm");

        if (!modal) {
            return;
        }

        if (form && form.dataset.submitting === "true") {
            return;
        }

        modal.classList.remove("show");

        reviewAction = null;
    }

    function confirmReview() {

        if (reviewAction !== "approve"
                && reviewAction !== "reject") {

            return;
        }

        const form = document.getElementById("reviewForm");

        if (!form || form.dataset.submitting === "true") {

            return;
        }

        if (!validateReviewNote(reviewAction)) {

            closeReviewModal();

            return;
        }

        const actionInput =
                document.getElementById("reviewAction");

        const confirmButton =
                document.getElementById("confirmReviewButton");

        actionInput.value = reviewAction;

        form.dataset.submitting = "true";

        confirmButton.disabled = true;

        confirmButton.textContent = "Đang xử lý...";

        form.submit();
    }

    // =========================================
    // 2. RECEIVE RETURN PRODUCT
    // =========================================

    function confirmReceiveProduct(form) {

        if (form.dataset.submitting === "true") {

            return false;
        }

        const confirmed = window.confirm(
                "Xác nhận cửa hàng đã nhận đủ số lượng "
                + "sản phẩm trả lại? "
                + "Sản phẩm sẽ chuyển sang chờ "
                + "kiểm tra chất lượng."
                );

        if (!confirmed) {

            return false;
        }

        form.dataset.submitting = "true";

        const button = form.querySelector(
                'button[type="submit"]'
                );

        if (button) {

            button.disabled = true;

            button.textContent = "Đang xử lý...";
        }

        return true;
    }

    // =========================================
    // 3. QUALITY CONTROL VALIDATION
    // =========================================

    function showQCError(form, message) {

        const error = form.querySelector(".qc-error");

        const errorText = form.querySelector(
                ".qc-error-text"
                );

        if (errorText) {

            errorText.textContent = message;
        }

        if (error) {

            error.classList.add("show");
        }
    }

    function clearQCError(form) {

        const error = form.querySelector(".qc-error");

        const errorText = form.querySelector(
                ".qc-error-text"
                );

        if (error) {

            error.classList.remove("show");
        }

        if (errorText) {

            errorText.textContent = "";
        }
    }

    function validateQCForm(event, form) {

        if (form.dataset.submitting === "true") {

            return false;
        }

        const actionInput = form.querySelector(
                ".qc-action"
                );

        const restockInput = form.querySelector(
                ".restock-checkbox"
                );

        const noteInput = form.querySelector(".qc-note");

        const submitter = event.submitter;

        const action = submitter
                ? submitter.dataset.qcAction
                : null;

        clearQCError(form);

        if (!actionInput || !restockInput) {

            showQCError(
                    form,
                    "Thông tin biểu mẫu QC không hợp lệ."
                    );

            return false;
        }

        if (action !== "qcPass" && action !== "qcFail") {

            showQCError(
                    form,
                    "Vui lòng chọn kết quả kiểm tra chất lượng."
                    );

            return false;
        }

        if (!noteInput || noteInput.value.trim().length < 1
                || noteInput.value.trim().length > 900) {
            showQCError(form, "Ghi chú QC phải từ 1 đến 900 ký tự.");
            if (noteInput) {
                noteInput.focus();
            }
            return false;
        }
        noteInput.value = noteInput.value.trim();

        // QC Fail không được nhập lại kho.

        if (action === "qcFail" && restockInput.checked) {

            showQCError(
                    form,
                    "Sản phẩm không đạt QC không được nhập kho. "
                    + "Vui lòng bỏ chọn nhập kho."
                    );

            restockInput.focus();

            return false;
        }

        let confirmMessage;

        if (action === "qcPass") {

            if (restockInput.checked) {

                confirmMessage =
                        "Xác nhận sản phẩm đạt QC "
                        + "và đủ điều kiện bán lại? "
                        + "Hệ thống sẽ nhập lại số lượng "
                        + "sản phẩm trả vào kho "
                        + "và tự động tạo hồ sơ hoàn tiền.";

            } else {

                confirmMessage =
                        "Xác nhận sản phẩm đạt QC? "
                        + "Sản phẩm sẽ không được nhập lại kho "
                        + "và hệ thống sẽ tự động tạo hồ sơ hoàn tiền.";
            }

        } else {

            confirmMessage =
                    "Xác nhận sản phẩm không đạt QC? "
                    + "Sản phẩm sẽ không được nhập kho "
                    + "và không được hoàn tiền.";
        }

        if (!window.confirm(confirmMessage)) {

            return false;
        }

        // Sử dụng hidden input để giữ action
        // khi các nút submit bị disable.

        actionInput.value = action;

        form.dataset.submitting = "true";

        form.querySelectorAll(
                'button[type="submit"]'
                ).forEach(function (button) {

            button.disabled = true;
        });

        if (submitter) {

            submitter.textContent = "Đang xử lý...";
        }

        return true;
    }

    // =========================================
    // 4. INITIALIZATION
    // =========================================

    document.addEventListener(
            "DOMContentLoaded",
            function () {

                const note =
                        document.getElementById("staffNote");

                const error =
                        document.getElementById("noteError");

                if (note && error) {

                    note.addEventListener(
                            "input",
                            function () {

                                if (this.value.trim() !== ""
                                        && this.value.trim().length <= 1000) {

                                    error.classList.remove("show");
                                }
                            }
                    );
                }

                // Xóa lỗi QC khi Staff thay đổi dữ liệu.

                document.querySelectorAll(
                        ".return-detail .qc-form"
                        ).forEach(function (form) {

                    const restockInput =
                            form.querySelector(".restock-checkbox");

                    if (restockInput) {

                        restockInput.addEventListener(
                                "change",
                                function () {

                                    clearQCError(form);
                                }
                        );
                    }
                });

                // Tự động ẩn thông báo.

                document.querySelectorAll(
                        ".return-detail .notification"
                        ).forEach(function (notification) {

                    setTimeout(function () {

                        notification.classList.add(
                                "notification-hide"
                                );

                        setTimeout(function () {

                            notification.remove();

                        }, 300);

                    }, 3500);
                });

                // Đóng modal khi click bên ngoài.

                const modal =
                        document.getElementById("reviewModal");

                if (modal) {

                    modal.addEventListener(
                            "click",
                            function (event) {

                                if (event.target === modal) {

                                    closeReviewModal();
                                }
                            }
                    );
                }
            }
    );

    // Đóng modal bằng phím Escape.

    document.addEventListener(
            "keydown",
            function (event) {

                if (event.key === "Escape") {

                    closeReviewModal();
                }
            }
    );

</script>

<%@include file="/WEB-INF/include/footer.jsp" %>