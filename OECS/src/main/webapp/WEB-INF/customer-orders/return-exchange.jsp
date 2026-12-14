<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@include file="/WEB-INF/include/header.jsp" %>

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

                <div class="fw-bold mb-1">

                    <i class="bi bi-info-circle-fill me-2"></i>
                    Lưu ý trước khi gửi yêu cầu

                </div>

                Chỉ đơn hàng đã giao thành công và hoàn tất
                mới đủ điều kiện yêu cầu trả hàng.

                <div class="mt-1">
                    Thời hạn trả hàng là 7 ngày kể từ
                    ngày nhận hàng.
                </div>

                <div class="mt-1">
                    Mỗi SKU vật lý trong cùng đơn hàng chỉ được gửi yêu cầu
                    trả một lần, kể cả khi yêu cầu trước đó bị từ chối.
                </div>

                <div class="mt-1">
                    Trả một phần: tối đa 5 SKU mỗi yêu cầu.
                    Trả toàn bộ: chọn tất cả SKU đã mua trong cùng một yêu cầu,
                    không giới hạn 5 SKU.
                </div>

                <div class="mt-1">
                    Bạn có thể gửi nhiều yêu cầu cho các SKU khác nhau
                    trong cùng một đơn hàng.
                </div>

                <div class="mt-1">
                    Nhân viên sẽ xem xét yêu cầu trước khi hướng dẫn gửi hàng.
                    Sau khi nhận và kiểm tra sản phẩm, cửa hàng sẽ xác định
                    điều kiện hoàn tiền. Việc hoàn tiền được xử lý ngoài hệ thống.
                </div>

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

                    <h5 class="section-title">

                        <i class="bi bi-receipt
                           text-primary me-2"></i>

                        Thông tin yêu cầu

                    </h5>

                    <div class="alert alert-light border
                         rounded-3 mb-0 small">

                        <i class="bi bi-shield-check
                           text-success me-2"></i>

                        Yêu cầu trả hàng sẽ được nhân viên
                        kiểm tra trước khi chấp nhận.

                    </div>

                </div>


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
                                Tối đa 5 SKU hoặc trả toàn bộ đơn hàng
                            </span>
                            <button type="button" id="selectAllSkuButton"
                                    class="btn btn-outline-primary btn-sm">
                                <c:choose>
                                    <c:when test="${orderItems.size() eq totalOrderSkuCount}">Chọn toàn bộ đơn hàng</c:when>
                                    <c:otherwise>Chọn tối đa 5 SKU</c:otherwise>
                                </c:choose>
                            </button>
                            <button type="button" id="clearSkuButton"
                                    class="btn btn-outline-secondary btn-sm">Bỏ chọn</button>
                        </div>

                    </div>

                    <p id="skuSelectionSummary" class="small text-muted" role="status" aria-live="polite"></p>

                    <c:choose>

                        <c:when test="${not empty orderItems}">

                            <c:forEach var="item"
                                       items="${orderItems}">

                                <div class="product-item">

                                    <div class="product-heading">

                                        <input type="checkbox"
                                               name="orderItemId"
                                               value="${item.orderItemId}"
                                               class="form-check-input
                                               product-checkbox
                                               item-checkbox"
                                               aria-label="Chọn SKU trả hàng">

                                        <div class="flex-grow-1">

                                            <div class="product-name">

                                                <c:out value="${item.productName}"/>



                                            </div>


                                            <div class="product-meta">

                                                <span class="meta-item">

                                                    <i class="bi bi-upc me-1"></i>

                                                    SKU:
                                                    <c:out value="${item.skuCode}"/>

                                                </span>

                                                <span class="meta-item">

                                                    <i class="bi bi-box me-1"></i>

                                                    Đã mua:
                                                    <c:out value="${item.quantity}"/>

                                                </span>

                                                <span class="meta-item">

                                                    <i class="bi bi-cash-coin me-1"></i>

                                                    Đơn giá:
                                                    <fmt:formatNumber
                                                        value="${item.price}"
                                                        pattern="#,##0"/> đ

                                                </span>

                                            </div>


                                            <div class="mt-3 text-muted small">
                                                <i class="bi bi-box-seam me-1"></i>
                                                Số lượng trả khi chọn: <strong>1</strong>
                                            </div>

                                        </div>

                                    </div>

                                </div>

                            </c:forEach>

                        </c:when>

                        <c:otherwise>

                            <div class="text-center py-5">

                                <i class="bi bi-inbox
                                   display-4
                                   text-secondary
                                   d-block mb-3"></i>

                                <h6 class="fw-bold">
                                    Không có sản phẩm
                                </h6>

                                <p class="text-muted small mb-0">
                                    Đơn hàng không có sản phẩm
                                    để tạo yêu cầu trả hàng.
                                </p>

                            </div>

                        </c:otherwise>

                    </c:choose>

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

                            <a class="btn btn-outline-secondary
                               rounded-3 px-4 py-2"
                               href="${pageContext.request.contextPath}/my-orders">

                            <i class="bi bi-arrow-left me-1"></i>

                            Quay lại đơn hàng

                        </a>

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

        function selectedCount() {
            return allCheckboxes.filter(function (checkbox) {
                return checkbox.checked;
            }).length;
        }

        function updateSelection() {
            const count = selectedCount();
            const full = totalOrderSkus > 0 && count === totalOrderSkus;
            if (!summary) return;
            summary.classList.toggle("text-danger", count > 5 && !full);
            summary.classList.toggle("text-muted", !(count > 5 && !full));
            summary.textContent = "Đã chọn " + count + "/" + totalOrderSkus
                    + " SKU ban đầu của đơn hàng."
                    + (full ? " Trả toàn bộ đơn hàng."
                    : count > 5 ? " Trả một phần chỉ được chọn tối đa 5 SKU." : "");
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
                        showValidationToast("Vui lòng chọn ít nhất một SKU muốn trả.");
                        return;
                    }

                    if (count > 5 && count !== totalOrderSkus) {
                        event.preventDefault();
                        showValidationToast("Trả một phần chỉ được chọn tối đa 5 SKU.");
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
