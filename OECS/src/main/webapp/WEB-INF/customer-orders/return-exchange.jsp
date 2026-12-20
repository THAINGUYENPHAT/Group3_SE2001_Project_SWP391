<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@include file="/WEB-INF/include/header.jsp" %>
<fmt:setLocale value="vi_VN"/>

<style>
    .return-form-page {
        color: #10213b;
    }

    .return-form-page .page-description {
        color: #71819a;
        font-size: 14px;
    }

    .return-form-page .form-card {
        background: #fff;
        border: 1px solid #dfe7f1;
        border-radius: 15px;
        padding: 24px;
        margin-bottom: 20px;
        box-shadow: 0 5px 18px rgba(27, 61, 99, .06);
    }

    .return-form-page .section-title {
        font-size: 17px;
        font-weight: 700;
        margin-bottom: 18px;
        color: #10213b;
    }

    .return-form-page .notice-box {
        padding: 16px 18px;
        background: #edf6ff;
        border: 1px solid #cfe5ff;
        border-left: 4px solid #1677ff;
        border-radius: 10px;
        color: #24558a;
        line-height: 1.7;
        font-size: 14px;
    }

    .return-form-page .product-item {
        padding: 20px 0;
        border-bottom: 1px solid #edf1f5;
    }

    .return-form-page .product-item:last-child {
        border-bottom: none;
        padding-bottom: 0;
    }

    .return-form-page .product-heading {
        display: flex;
        align-items: flex-start;
        gap: 12px;
    }

    .return-form-page .product-checkbox {
        width: 18px;
        height: 18px;
        margin-top: 3px;
        flex-shrink: 0;
        cursor: pointer;
    }

    .return-form-page .product-name {
        font-weight: 700;
        color: #10213b;
        overflow-wrap: anywhere;
    }

    .return-form-page .product-meta {
        display: flex;
        flex-wrap: wrap;
        gap: 8px;
        margin-top: 10px;
    }

    .return-form-page .meta-item {
        padding: 6px 10px;
        background: #f7f9fc;
        border: 1px solid #e5eaf1;
        border-radius: 7px;
        color: #71819a;
        font-size: 12px;
    }

    .return-form-page .form-label {
        font-size: 13px;
        font-weight: 600;
        color: #334155;
    }

    .return-form-page .form-control {
        border-color: #d5dfeb;
        border-radius: 8px;
        padding: 10px 12px;
        font-size: 14px;
    }

    .return-form-page .form-control:focus {
        border-color: #1677ff;
        box-shadow: 0 0 0 .2rem rgba(22, 119, 255, .12);
    }

    .return-form-page textarea.form-control {
        min-height: 120px;
        resize: vertical;
    }

    .return-form-page .actions {
        display: flex;
        flex-wrap: wrap;
        gap: 10px;
    }


    .return-form-page .error-message,
    .return-form-page .validation-toast {
        display: flex;
        align-items: center;
        gap: 12px;
        position: fixed;
        top: 90px;
        right: 28px;
        z-index: 10000;
        width: max-content;
        max-width: min(450px, calc(100vw - 32px));
        padding: 16px 20px;
        border-radius: 12px;
        font-size: 14px;
        font-weight: 600;
        line-height: 1.5;
        color: #b91c1c;
        background: #fef2f2;
        border: 1px solid #fca5a5;
        border-left: 5px solid #ef4444;
        box-shadow: 0 10px 30px rgba(15, 23, 42, .15);
        animation: notification-in .3s ease-out;
    }

    .return-form-page .notification-icon {
        flex-shrink: 0;
        display: flex;
        align-items: center;
        justify-content: center;
        width: 32px;
        height: 32px;
        border-radius: 50%;
        font-size: 18px;
        font-weight: 700;
        color: #dc2626;
        background: #fee2e2;
    }

    .return-form-page .notification-hide {
        animation: notification-out .25s ease-in forwards;
        pointer-events: none;
    }


    .return-form-page .success-message {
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
        color: #166534;
        background: #f0fdf4;
        border: 1px solid #86efac;
        border-left: 5px solid #22c55e;
        box-shadow: 0 10px 30px rgba(15, 23, 42, .15);
        animation: notification-in .3s ease-out;
    }

    .return-form-page .success-message .notification-icon {
        color: #15803d;
        background: #dcfce7;
    }


    .return-form-page .success-panel {
        padding: 45px 24px;
        text-align: center;
        background: #fff;
        border: 1px solid #dfe7f1;
        border-radius: 15px;
        box-shadow: 0 5px 18px rgba(27, 61, 99, .06);
    }

    .return-form-page .success-panel .success-icon {
        width: 68px;
        height: 68px;
        margin: 0 auto 18px;
        display: flex;
        align-items: center;
        justify-content: center;
        border-radius: 50%;
        background: #dcfce7;
        color: #15803d;
        font-size: 32px;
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

    @media (max-width: 600px) {
        .return-form-page .error-message,
        .return-form-page .validation-toast,
        .return-form-page .success-message {
            top: 82px;
            right: 12px;
            max-width: calc(100vw - 24px);
            padding: 12px 14px;
        }
    }

    @media (max-width: 576px) {
        .return-form-page .form-card {
            padding: 17px;
        }

        .return-form-page .actions .btn {
            width: 100%;
        }
    }

    .return-form-page .device-group {
        border:1px solid #dfe7f1;
        border-radius:12px;
        padding:16px;
        margin:12px 0;
    }
    .return-form-page .device-header {
        display:flex;
        align-items:center;
        gap:14px;
    }
    .return-form-page .device-image {
        width:68px;
        height:68px;
        object-fit:contain;
        border:1px solid #e5eaf1;
        border-radius:10px;
        padding:4px;
        flex:none;
    }
    .return-form-page .device-info {
        flex:1;
        min-width:0;
        overflow-wrap:anywhere;
    }
    .return-form-page .device-price {
        text-align:right;
        font-weight:700;
        white-space:nowrap;
    }
    .return-form-page .device-option {
        display:flex;
        align-items:center;
        gap:12px;
        padding:12px;
        margin-top:8px;
        border:1px solid #dfe7f1;
        border-radius:9px;
        cursor:pointer;
        overflow-wrap:anywhere;
    }
    .return-form-page .device-option:hover, .return-form-page .device-option:has(:checked) {
        border-color:#2563eb;
        background:#eff6ff;
    }
    .return-form-page .device-option:focus-within {
        outline:2px solid #2563eb;
        outline-offset:2px;
    }
    .return-form-page .device-code {
        font-size:14px;
        font-weight:600;
        color:#334155;
    }
    .return-form-page .device-code-help {
        font-size:13px;
        color:#526784;
        background:#f5f8fc;
        border-radius:8px;
        padding:12px;
        margin:12px 0;
    }
    @media (max-width:576px) {
        .return-form-page .device-header {
            flex-wrap:wrap;
        }
        .return-form-page .device-price {
            flex-basis:100%;
            text-align:right;
        }
    }
</style>

<div class="return-form-page container py-4">


    <c:if test="${not empty successMessage}">
        <div class="success-message notification"
             role="status">
            <span class="notification-icon">✓</span>

            <span>
                <c:out value="${successMessage}"/>
            </span>
        </div>
    </c:if>


    <div class="d-flex flex-column flex-md-row
         justify-content-between
         align-items-start
         align-items-md-center gap-3 mb-4">

        <div>
            <h3 class="fw-bold text-dark mb-1">
                <i class="bi bi-arrow-counterclockwise
                   text-primary me-2"></i>
                Yêu cầu trả hàng
            </h3>

            <p class="page-description mb-0">
                Chọn sản phẩm trong đơn hàng và gửi yêu cầu
                để nhân viên cửa hàng xem xét.
            </p>
        </div>
    </div>

    <c:choose>


        <c:when test="${not empty successMessage}">

            <div class="success-panel">

                <div class="success-icon">
                    <i class="bi bi-check-lg"></i>
                </div>

                <h4 class="fw-bold mb-2"
                    style="color: #10213b;">
                    Gửi yêu cầu thành công!
                </h4>

                <p class="text-muted mb-2">
                    <c:out value="${successMessage}"/>
                </p>

                <p class="text-muted small mb-4">
                    Yêu cầu trả hàng của bạn đã được ghi nhận.
                    Nhân viên sẽ kiểm tra và liên hệ với bạn
                    để hướng dẫn các bước tiếp theo.
                </p>

                <a href="${pageContext.request.contextPath}/my-orders"
                   class="btn btn-primary rounded-3 px-4 py-2">

                    <i class="bi bi-arrow-left me-2"></i>
                    Quay về đơn hàng
                </a>

            </div>

        </c:when>


        <c:otherwise>


            <div class="notice-box mb-4">
                <div class="fw-bold mb-2"><i class="bi bi-info-circle-fill me-2"></i>Chính sách trả hàng</div>
                <div>Chỉ áp dụng cho đơn đã giao thành công, trong vòng 7 ngày kể từ ngày nhận hàng.</div>
                <div>Mỗi thiết bị chỉ được gửi yêu cầu trả một lần, kể cả khi yêu cầu bị từ chối.</div>
                <div>Tối đa 5 sản phẩm mỗi yêu cầu trả một phần, hoặc trả toàn bộ đơn hàng trong một yêu cầu.</div>
                <div>Bạn có thể gửi yêu cầu riêng cho các thiết bị khác chưa từng yêu cầu trả.</div>
                <div>Cửa hàng xem xét yêu cầu, kiểm tra hàng nhận lại rồi mới xác định điều kiện hoàn tiền. Việc chuyển tiền hoàn được xử lý ngoài hệ thống.</div>
            </div>

            <c:if test="${not empty errorMessage}">

                <div class="error-message notification"
                     role="alert">

                    <span class="notification-icon">!</span>

                    <span>
                        <c:out value="${errorMessage}"/>
                    </span>

                </div>

            </c:if>


            <form method="post"
                  action="${pageContext.request.contextPath}/return-exchange"
                  id="returnExchangeForm"
                  data-total-order-skus="<c:out value='${totalOrderSkuCount}'/>">
                <input type="hidden"
                       name="csrfToken"
                       value="<c:out value='${sessionScope.returnCsrfToken}'/>">

                <input type="hidden"
                       name="orderId"
                       value="${orderId}">


                <div class="form-card">

                    <div class="d-flex flex-column
                         flex-sm-row
                         justify-content-between
                         align-items-sm-center
                         gap-2 mb-3">

                        <h5 class="section-title mb-0">

                            <i class="bi bi-box-seam
                               text-primary me-2"></i>

                            Chọn sản phẩm trả hàng

                        </h5>

                        <div class="d-flex flex-wrap gap-2 align-items-center">
                            <span class="text-muted small">
                                Tối đa 5 sản phẩm hoặc trả toàn bộ đơn hàng
                            </span>
                            <c:if test="${orderItems.size() eq totalOrderSkuCount or orderItems.size() le 5}">
                                <button type="button" id="selectAllSkuButton"
                                        class="btn btn-outline-primary btn-sm">
                                    <c:choose>
                                        <c:when test="${orderItems.size() eq totalOrderSkuCount}">Chọn toàn bộ đơn hàng</c:when>
                                        <c:otherwise>Chọn tất cả còn đủ điều kiện</c:otherwise>
                                    </c:choose>
                                </button>
                            </c:if>
                            <button type="button" id="clearSkuButton"
                                    class="btn btn-outline-secondary btn-sm">Bỏ chọn</button>
                        </div>

                    </div>

                    <p id="skuSelectionSummary" class="small text-muted" role="status" aria-live="polite"></p>

                    <div class="device-code-help">
                        <i class="bi bi-info-circle me-1"></i>
                        <strong>Cách nhận biết thiết bị:</strong> Đối chiếu mã định danh OECS trên tem của thiết bị hoặc hộp sản phẩm.
                        Nếu không tìm thấy mã hoặc không chắc chắn, hãy liên hệ cửa hàng trước khi gửi yêu cầu.
                    </div>
                    <c:forEach var="group" items="${returnGroups}">
                        <div class="device-group">
                            <div class="device-header">
                                <c:choose>
                                    <c:when test="${not empty group.imageUrl}">
                                        <img class="device-image" src="${pageContext.request.contextPath}/<c:out value='${group.imageUrl}'/>" alt="" loading="lazy">
                                    </c:when>
                                    <c:otherwise>
                                        <div class="device-image d-flex align-items-center justify-content-center"><i class="bi bi-box-seam fs-4"></i></div>
                                        </c:otherwise>
                                    </c:choose>
                                <div class="device-info">
                                    <div class="product-name"><c:out value="${group.productName}"/></div>
                                    <div class="small text-muted"><c:out value="${group.variantLabel}" default=""/></div>
                                    <div class="small text-muted">Có thể chọn: ${group.eligibleCount} sản phẩm</div>
                                </div>
                                <div class="device-price">
                                    <fmt:formatNumber value="${group.price}" pattern="#,##0"/> ₫
                                    <div class="small text-muted fw-normal">Đơn giá</div>
                                </div>
                            </div>
                            <div class="small text-muted mt-3">Chọn đúng thiết bị theo mã trên tem:</div>
                            <c:forEach var="item" items="${group.devices}" varStatus="loop">
                                <label class="device-option">
                                    <input type="checkbox" name="orderItemId" value="${item.orderItemId}"
                                           class="form-check-input product-checkbox item-checkbox"
                                           data-price="<c:out value='${item.price}'/>" />
                                    <span>
                                        <span class="d-block fw-semibold">Thiết bị ${loop.count}</span>
                                        <span class="device-code">Mã định danh: <c:out value="${item.skuCode}"/></span>
                                    </span>
                                </label>
                            </c:forEach>
                        </div>
                    </c:forEach>
                    <div class="mt-3 pt-3 border-top" id="refundPreview" aria-live="polite">
                        <h5 class="section-title mb-3">Chi tiết hoàn tiền dự kiến</h5>
                        <div class="d-flex justify-content-between gap-2 mb-2"><span>Giá trị sản phẩm trả</span><strong id="selectedReturnValue">0 ₫</strong></div>
                        <div class="d-flex justify-content-between gap-2 mb-2"><span>Giảm giá phân bổ</span><strong id="previewDiscount" class="text-danger">0 ₫</strong></div>
                        <div class="d-none justify-content-between gap-2 mb-2" id="previewShippingRow"><span>Hoàn phí giao hàng ban đầu</span><strong id="previewShipping">0 ₫</strong></div>
                        <div class="d-flex justify-content-between align-items-center gap-2 border-top pt-3 mt-3"><strong>Tiền hoàn dự kiến</strong><strong id="previewTotal" class="text-primary fs-5">0 ₫</strong></div>
                        <div id="previewStatus" class="small text-muted mt-2">Chọn sản phẩm để tính tiền hoàn.</div>
                        <div class="small text-muted mt-2">Số tiền hoàn chính thức được xác định sau khi cửa hàng kiểm tra sản phẩm.</div>
                    </div>
                </div>

                <div class="form-card">

                    <h5 class="section-title">

                        <i class="bi bi-chat-left-text
                           text-primary me-2"></i>

                        Lý do trả hàng

                    </h5>

                    <div class="mb-3">

                        <label for="reason"
                               class="form-label">

                            Lý do

                        </label>

                        <textarea
                            id="reason"
                            name="reason"
                            class="form-control"
                            maxlength="1000"
                            required
                            placeholder="Mô tả lý do bạn muốn trả hàng..."><c:out value="${reason}"/></textarea>

                        <div class="form-text">
                            Tối đa 1000 ký tự.
                        </div>

                    </div>

                    <div class="actions mt-4">

                        <button
                            type="submit"
                            class="btn btn-primary rounded-3
                            px-4 py-2"
                            id="submitReturnButton"
                            <c:if test="${empty orderItems}">disabled</c:if>>

                                <i class="bi bi-send me-1"></i>

                                Gửi yêu cầu trả hàng

                            </button>
                        </div>

                    </div>

                </form>

        </c:otherwise>

    </c:choose>

</div>

<script>
    (function () {


        document.querySelectorAll(
                ".return-form-page .notification"
                ).forEach(function (message) {

            setTimeout(function () {

                message.classList.add(
                        "notification-hide"
                        );
                setTimeout(function () {
                    message.remove();
                }, 300);

            }, 3500);

        });


        function showValidationToast(message) {

            document.querySelectorAll(
                    ".return-form-page .validation-toast"
                    ).forEach(function (toast) {
                toast.remove();
            });

            const container = document.querySelector(
                    ".return-form-page"
                    );

            if (!container) {
                return;
            }

            const toast = document.createElement("div");

            toast.className = "validation-toast";
            toast.setAttribute("role", "alert");

            const icon = document.createElement("span");
            icon.className = "notification-icon";
            icon.textContent = "!";

            const text = document.createElement("span");
            text.textContent = message;

            toast.appendChild(icon);
            toast.appendChild(text);

            container.appendChild(toast);

            setTimeout(function () {

                toast.classList.add(
                        "notification-hide"
                        );

                setTimeout(function () {
                    toast.remove();
                }, 300);

            }, 3500);
        }


        const form = document.getElementById(
                "returnExchangeForm"
                );

        if (!form) {
            return;
        }

        const allCheckboxes = Array.from(form.querySelectorAll(
                ".item-checkbox:not(:disabled)"));
        const totalOrderSkus = Number(form.dataset.totalOrderSkus);
        const summary = document.getElementById("skuSelectionSummary");
        const selectAllButton = document.getElementById("selectAllSkuButton");
        const clearButton = document.getElementById("clearSkuButton");

        const previewStatus = document.getElementById("previewStatus");
        const previewSubmit = document.getElementById("submitReturnButton");
        let previewSequence = 0;
        let previewReady = false;
        let previewAbort = null;
        document.addEventListener("turbo:before-render", () => {
            ++previewSequence;
            previewAbort?.abort();
            document.getElementById("previewShippingRow").classList.add("d-none");
            document.getElementById("previewShippingRow").classList.remove("d-flex");
            previewReady = false;
        }, {once: true});
        const money = value => new Intl.NumberFormat("vi-VN", {maximumFractionDigits: 0}).format(value) + " ₫";
        function setPreviewMoney(id, value, deduction) {
            document.getElementById(id).textContent = value == null ? "—" : (deduction && Number(value) > 0 ? "−" : "") + money(Number(value));
        }
        async function updateRefundPreview(count, full) {
            const sequence = ++previewSequence;
            if (previewAbort)
                previewAbort.abort();
            previewAbort = null;
            document.getElementById("previewShippingRow").classList.add("d-none");
            document.getElementById("previewShippingRow").classList.remove("d-flex");
            previewReady = false;
            previewSubmit.disabled = true;
            for (const id of ["previewDiscount", "previewShipping", "previewTotal"])
                setPreviewMoney(id, count === 0 ? 0 : null, false);
            previewStatus.classList.remove("text-danger");
            if (!count || (count > 5 && !full)) {
                previewStatus.textContent = !count ? "Chọn sản phẩm để tính tiền hoàn." : "Vượt giới hạn số lượng trả một phần.";
                return;
            }
            previewStatus.textContent = "Đang tính tiền hoàn dự kiến…";
            const controller = new AbortController();
            previewAbort = controller;
            try {
                const url = new URL(form.getAttribute("action"), window.location.href);
                url.searchParams.set("view", "refundPreview");
                url.searchParams.set("orderId", form.querySelector('[name="orderId"]').value);
                allCheckboxes.filter(c => c.checked).forEach(c => url.searchParams.append("orderItemId", c.value));
                const response = await fetch(url, {headers: {Accept: "application/json"}, cache: "no-store", signal: controller.signal});
                if (response.redirected || !(response.headers.get("content-type") || "").includes("application/json")) {
                    throw new Error("Phiên đăng nhập hoặc kết nối không còn hợp lệ. Vui lòng tải lại trang.");
                }
                const data = await response.json();
                if (sequence !== previewSequence)
                    return;
                if (!response.ok || data.error || ![data.gross, data.discount, data.shipping, data.total].every(v => typeof v === "number" && Number.isFinite(v))) {
                    throw new Error(data.error || "Chưa tính được tiền hoàn. Vui lòng thử lại.");
                }
                setPreviewMoney("selectedReturnValue", data.gross, false);
                setPreviewMoney("previewDiscount", data.discount, true);
                setPreviewMoney("previewShipping", data.shipping, false);
                const shippingRow = document.getElementById("previewShippingRow");
                shippingRow.classList.toggle("d-none", !(Number(data.shipping) > 0));
                shippingRow.classList.toggle("d-flex", Number(data.shipping) > 0);
                setPreviewMoney("previewTotal", data.total, false);
                previewStatus.textContent = "Áp dụng nếu tất cả sản phẩm đã chọn đạt kiểm tra. Số tiền chính thức được tính lại khi xử lý hoàn tiền.";
                previewReady = true;
                previewSubmit.disabled = false;
            } catch (error) {
                if (sequence !== previewSequence || error.name === "AbortError")
                    return;
                previewStatus.classList.add("text-danger");
                previewStatus.textContent = "Không tính được tiền hoàn: " + (error.message || "Vui lòng thử lại.");
            }
        }

        function selectedCount() {
            return allCheckboxes.filter(function (checkbox) {
                return checkbox.checked;
            }).length;
        }

        function updateSelection() {
            const count = selectedCount();
            const full = totalOrderSkus > 0 && count === totalOrderSkus;
            const value = allCheckboxes.reduce(function (sum, checkbox) {
                return sum + (checkbox.checked ? Number(checkbox.dataset.price || 0) : 0);
            }, 0);
            const valueLabel = document.getElementById("selectedReturnValue");
            if (valueLabel)
                valueLabel.textContent = new Intl.NumberFormat("vi-VN").format(value) + " ₫";
            updateRefundPreview(count, full);
            if (!summary)
                return;
            summary.classList.toggle("text-danger", count > 5 && !full);
            summary.classList.toggle("text-muted", !(count > 5 && !full));
            summary.textContent = "Đã chọn " + count + "/" + totalOrderSkus
                    + " sản phẩm trong đơn hàng."
                    + (full ? " Trả toàn bộ đơn hàng."
                            : count > 5 ? " Trả một phần chỉ được chọn tối đa 5 sản phẩm." : "");
        }

        allCheckboxes.forEach(function (checkbox) {
            checkbox.addEventListener("change", updateSelection);
        });

        if (selectAllButton) {
            selectAllButton.addEventListener("click", function () {
                const limit = allCheckboxes.length === totalOrderSkus
                        ? totalOrderSkus : Math.min(5, allCheckboxes.length);
                allCheckboxes.forEach(function (checkbox, index) {
                    checkbox.checked = index < limit;
                });
                updateSelection();
            });
        }

        if (clearButton) {
            clearButton.addEventListener("click", function () {
                allCheckboxes.forEach(function (checkbox) {
                    checkbox.checked = false;
                });
                updateSelection();
            });
        }

        updateSelection();

        form.addEventListener(
                "submit",
                function (event) {
                    const count = selectedCount();
                    if (count === 0) {
                        event.preventDefault();
                        showValidationToast("Vui lòng chọn ít nhất một sản phẩm muốn trả.");
                        return;
                    }

                    if (count > 5 && count !== totalOrderSkus) {
                        event.preventDefault();
                        showValidationToast("Trả một phần chỉ được chọn tối đa 5 sản phẩm.");
                        return;
                    }

                    if (!previewReady) {
                        event.preventDefault();
                        showValidationToast("Vui lòng đợi hệ thống tính tiền hoàn hoặc chọn lại sản phẩm.");
                        return;
                    }

                    const reasonInput =
                            document.getElementById("reason");

                    const reason = reasonInput
                            ? reasonInput.value.trim()
                            : "";

                    if (reason.length === 0) {

                        event.preventDefault();

                        showValidationToast(
                                "Vui lòng nhập lý do trả hàng."
                                );

                        if (reasonInput) {
                            reasonInput.focus();
                        }

                        return;
                    }

                    if (reason.length > 1000) {

                        event.preventDefault();

                        showValidationToast(
                                "Lý do trả hàng không được vượt quá 1000 ký tự."
                                );

                        return;
                    }

                }
        );

    })();
</script>

<%@include file="/WEB-INF/include/footer.jsp" %>
