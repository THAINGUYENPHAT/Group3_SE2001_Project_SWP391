<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="cart"/>
<c:set var="orderTitle" value="Giỏ hàng"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>

<style>

    .cart-page {
        background: #f8fafc;
        min-height: 75vh;
        padding: 32px 0 60px;
    }

    .cart-panel {
        background: white;
        border: 1px solid #e2e8f0;
        border-radius: 14px;
        overflow: hidden;
    }

    .cart-title {
        color: #142b4a;
        font-weight: 800;
    }

    .cart-table th {
        white-space: nowrap;
        background: #f1f5f9;
        color: #475569;
    }

    .cart-table td {
        vertical-align: middle;
        padding: 18px 12px;
    }

    .cart-product-name {
        font-weight: 700;
        color: #1e293b;
        text-decoration: none;
    }

    .cart-variant-label {
        font-size: 13px;
        color: #64748b;
        max-width: 320px;
        overflow-wrap: anywhere;
    }

    .cart-summary {
        position: sticky;
        top: 100px;
        padding: 24px;
    }

    .cart-price {
        color: #dc2626;
        font-weight: 700;
        white-space: nowrap;
    }

    .quantity-form {
        display: flex;
        gap: 6px;
        min-width: 140px;
        align-items: center;
    }

    .quantity-form input {
        width: 65px;
        text-align: center;
        appearance: textfield;
        -moz-appearance: textfield;
    }

    .quantity-form input::-webkit-inner-spin-button,
    .quantity-form input::-webkit-outer-spin-button {
        -webkit-appearance: none;
        margin: 0;
    }

    .quantity-form .btn {
        min-width: 30px;
        flex-shrink: 0;
    }

    @media (max-width: 991px) {

        .cart-summary {
            position: static;
        }
    }

</style>

<div class="cart-page">

    <div class="container">

        <div class="d-flex justify-content-between
             align-items-center flex-wrap gap-3 mb-4">

            <h2 class="cart-title mb-0">

                <i class="bi bi-cart3 me-2"></i>

                Giỏ hàng của bạn

            </h2>

            <a href="${pageContext.request.contextPath}/shop"
               class="btn btn-outline-primary">

                <i class="bi bi-arrow-left me-1"></i>

                Tiếp tục mua sắm

            </a>

        </div>

        <!-- THÔNG BÁO -->

        <c:if test="${not empty successMessage}">

            <div class="alert alert-success">

                <c:out value="${successMessage}"/>

            </div>

        </c:if>

        <c:if test="${not empty errorMessage}">

            <div class="alert alert-danger">

                <c:out value="${errorMessage}"/>

            </div>

        </c:if>

        <div id="cartAjaxMessage" class="alert d-none" role="status" aria-live="polite"></div>

        <c:choose>

            <c:when test="${not empty cartItems}">

                <div class="row g-4">

                    <!-- DANH SÁCH GIỎ HÀNG -->

                    <div class="col-lg-9">

                        <div class="cart-panel">

                            <!-- FORM LƯU SẢN PHẨM ĐƯỢC CHỌN -->

                            <form id="selectCartForm"
                                  method="post"
                                  action="${pageContext.request.contextPath}/cart">

                                <input type="hidden"
                                       name="action"
                                       value="select">

                                <input type="hidden"
                                       name="csrfToken"
                                       value="<c:out value='${csrfToken}'/>">

                            </form>

                            <!-- Form xoa nhieu san pham -->
                            <form id="removeSelectedForm"
                                  method="post"
                                  action="${pageContext.request.contextPath}/cart"
                                  onsubmit="if (!document.querySelector('input[name=removeItems]:checked')) {
                                              alert('Vui lòng chọn ít nhất một sản phẩm để xóa.');
                                              return false;
                                          }
                                          return confirm('Xóa các sản phẩm đã chọn khỏi giỏ hàng?');">

                                <input type="hidden"
                                       name="action"
                                       value="removeSelected">

                                <input type="hidden"
                                       name="csrfToken"
                                       value="<c:out value='${csrfToken}'/>">

                            </form>


                            <div class="table-responsive">

                                <table class="table cart-table
                                       table-hover mb-0">

                                    <thead>

                                        <tr>

                                            <th>

                                                <input type="checkbox"
                                                       id="selectAll"
                                                       class="form-check-input"
                                                       aria-label="Chọn tất cả">

                                            </th>

                                            <th>Sản phẩm</th>
                                            <th>Đơn giá</th>
                                            <th>Số lượng</th>
                                            <th>Thành tiền</th>
                                            <th>Xóa chọn</th>

                                        </tr>

                                    </thead>

                                    <tbody>

                                        <c:forEach items="${cartItems}"
                                                   var="item">

                                            <tr data-cart-id="${item.cartItemId}">

                                                <!-- CHECKBOX -->

                                                <td>

                                                    <input type="checkbox"
                                                           name="selectedItems"
                                                           form="selectCartForm"
                                                           class="form-check-input cart-check"
                                                           value="${item.cartItemId}"
                                                           data-subtotal="${item.subtotal}"
                                                           aria-label="Chọn sản phẩm"
                                                           ${selectedItemIds.contains(item.cartItemId) ? 'checked' : ''}
                                                           ${not item.purchasable ? 'disabled' : ''}>

                                                </td>

                                                <!-- PRODUCT -->

                                                <td>

                                                    <a class="cart-product-name"
                                                       href="${pageContext.request.contextPath}/shop?action=detail&id=${item.productId}">

                                                        <c:out value="${item.productName}"/>

                                                    </a>

                                                    <div class="cart-variant-label">

                                                        <c:out value="${item.variantLabel}"/>

                                                    </div>

                                                    <small class="cart-stock-label ${item.purchasable ? 'text-success' : 'text-danger'}">
                                                        <c:choose>
                                                            <c:when test="${not item.active}">Ngừng kinh doanh</c:when>
                                                            <c:when test="${item.availableQuantity eq 0}">Hết hàng</c:when>
                                                            <c:when test="${item.quantity gt item.availableQuantity}">Không đủ tồn kho. Còn ${item.availableQuantity}</c:when>
                                                            <c:otherwise>Còn ${item.availableQuantity} sản phẩm</c:otherwise>
                                                        </c:choose>
                                                    </small>

                                                </td>

                                                <!-- PRICE -->

                                                <td class="cart-price cart-unit-price">

                                                    <fmt:formatNumber
                                                        value="${item.priceAmount}"
                                                        pattern="#,##0.##"/>

                                                    ₫

                                                </td>

                                                <!-- QUANTITY -->

                                                <td>

                                                    <form method="post" class="quantity-form"
                                                          action="${pageContext.request.contextPath}/cart"
                                                          data-editable="${item.active and item.availableQuantity gt 0}">
                                                        <input type="hidden" name="action" value="update">
                                                        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                                                        <input type="hidden" name="cartItemId" value="${item.cartItemId}">
                                                        <button type="button" class="btn btn-outline-secondary btn-sm qty-minus"
                                                                aria-label="Giảm số lượng"
                                                                ${not item.active or item.availableQuantity eq 0 or item.quantity le 1 ? 'disabled' : ''}>−</button>
                                                        <input type="number" name="quantity" class="form-control form-control-sm"
                                                               min="1" max="${item.availableQuantity}" step="1"
                                                               value="${item.quantity}" data-saved="${item.quantity}"
                                                               aria-label="Số lượng sản phẩm" required
                                                               ${not item.active or item.availableQuantity eq 0 ? 'disabled' : ''}>
                                                        <button type="button" class="btn btn-outline-secondary btn-sm qty-plus"
                                                                aria-label="Tăng số lượng"
                                                                ${not item.active or item.quantity ge item.availableQuantity ? 'disabled' : ''}>+</button>
                                                        <noscript><button type="submit" class="btn btn-outline-primary btn-sm">Lưu</button></noscript>
                                                    </form>

                                                </td>

                                                <!-- SUBTOTAL -->

                                                <td class="cart-price cart-subtotal">

                                                    <fmt:formatNumber
                                                        value="${item.subtotal}"
                                                        pattern="#,##0.##"/>

                                                    ₫

                                                </td>

                                                <!-- REMOVE ITEM -->

                                                <td>
                                                    <!-- Checkbox chon san pham can xoa -->
                                                    <input type="checkbox"
                                                           name="removeItems"
                                                           form="removeSelectedForm"
                                                           class="form-check-input"
                                                           value="${item.cartItemId}"
                                                           aria-label="Chọn xóa sản phẩm">

                                                    <form method="post"
                                                          action="${pageContext.request.contextPath}/cart">

                                                        <input type="hidden"
                                                               name="action"
                                                               value="remove">

                                                        <input type="hidden"
                                                               name="csrfToken"
                                                               value="<c:out value='${csrfToken}'/>">

                                                        <input type="hidden"
                                                               name="cartItemId"
                                                               value="${item.cartItemId}">

                                                        <button type="submit"
                                                                class="btn btn-outline-danger btn-sm"
                                                                aria-label="Xóa sản phẩm">

                                                            <i class="bi bi-trash"></i>

                                                        </button>

                                                    </form>

                                                </td>

                                            </tr>

                                        </c:forEach>

                                    </tbody>

                                </table>

                            </div>

                            <div class="d-flex justify-content-between
                                 align-items-center flex-wrap gap-2
                                 p-3 border-top">

                                <form method="post"
                                      action="${pageContext.request.contextPath}/cart"
                                      onsubmit="return confirm('Bạn có muốn xóa toàn bộ giỏ hàng?');">

                                    <input type="hidden"
                                           name="action"
                                           value="clear">

                                    <input type="hidden"
                                           name="csrfToken"
                                           value="<c:out value='${csrfToken}'/>">

                                    <button type="submit"
                                            class="btn btn-outline-danger">

                                        Xóa toàn bộ

                                    </button>

                                </form>
                                <button type="submit"
                                        form="removeSelectedForm"
                                        class="btn btn-outline-danger">

                                    <i class="bi bi-trash me-1"></i>
                                    Xóa mục đã chọn

                                </button>

                            </div>

                        </div>

                    </div>

                    <!-- ORDER SUMMARY -->

                    <div class="col-lg-3">

                        <div class="cart-panel cart-summary">

                            <h5 class="fw-bold mb-4">

                                Tóm tắt giỏ hàng

                            </h5>

                            <div class="d-flex
                                 justify-content-between mb-3">

                                <span class="text-muted">

                                    Tổng giỏ hàng

                                </span>

                                <strong id="cartTotal">

                                    <fmt:formatNumber
                                        value="${total}"
                                        pattern="#,##0.##"/>

                                    ₫

                                </strong>

                            </div>

                            <div class="d-flex
                                 justify-content-between mb-3">

                                <span class="text-muted">

                                    Đã chọn

                                </span>

                                <strong id="selectedCount">

                                    0

                                </strong>

                            </div>

                            <hr>

                            <div class="text-muted mb-2">

                                Tạm tính sản phẩm đã chọn

                            </div>

                            <h4 class="cart-price"
                                id="selectedTotal">

                                <fmt:formatNumber
                                    value="${selectedTotal}"
                                    pattern="#,##0.##"/>

                                ₫

                            </h4>

                            <button type="submit"
                                    form="selectCartForm"
                                    name="next"
                                    value="checkout"
                                    id="checkoutButton"
                                    class="btn btn-primary w-100 mt-3">

                                Thanh toán

                            </button>

                            <p class="small text-muted mt-2">

                                Voucher sẽ được áp dụng ở bước thanh toán.

                            </p>

                        </div>

                    </div>

                </div>

            </c:when>

            <c:otherwise>

                <div class="cart-panel text-center p-5">

                    <i class="bi bi-cart-x
                       text-secondary display-3"></i>

                    <h4 class="fw-bold mt-4">

                        Giỏ hàng đang trống

                    </h4>

                    <p class="text-muted">

                        Hãy chọn sản phẩm bạn muốn mua.

                    </p>

                    <a href="${pageContext.request.contextPath}/shop"
                       class="btn btn-primary">

                        Khám phá sản phẩm

                    </a>

                </div>

            </c:otherwise>

        </c:choose>

    </div>

</div>

<<<<<<< HEAD
<script>
    (function () {
        const page = document.querySelector(".cart-page");
        const selectAll = document.getElementById("selectAll");
        const selectedTotal = document.getElementById("selectedTotal");
        const selectedCount = document.getElementById("selectedCount");
        const cartTotal = document.getElementById("cartTotal");
        const checkout = document.getElementById("checkoutButton");
        const notice = document.getElementById("cartAjaxMessage");
        if (!selectAll || !checkout || !page) return;

        const forms = Array.from(page.querySelectorAll(".quantity-form"));
        const rows = Array.from(page.querySelectorAll("tr[data-cart-id]"));
        const formatter = new Intl.NumberFormat("vi-VN", {maximumFractionDigits: 2});
        const money = value => formatter.format(Number(value)) + " ₫";
        let busy = false;
        let stale = false;
        let mutationPending = false;
        const lifecycle = new AbortController();
        const signal = lifecycle.signal;
        document.addEventListener("turbo:before-render", () => lifecycle.abort(), {once: true, signal});
        // Do not abort an in-flight POST: the server may have already committed it.
        // Prevent ordinary link navigation while a cart mutation is in flight.
        document.addEventListener("click", event => {
            if (!busy && !mutationPending) return;
            const link = event.target instanceof Element ? event.target.closest("a[href]") : null;
            if (!link || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey ||
                    link.hasAttribute("target") || link.hasAttribute("download")) return;
            event.preventDefault();
            showMessage("Đang cập nhật giỏ hàng, vui lòng thử lại sau khi lưu xong.", "warning");
        }, {capture: true, signal});
        document.addEventListener("turbo:before-visit", event => {
            if (!busy) return;
            event.preventDefault();
            showMessage("Đang cập nhật số lượng, vui lòng thử lại sau khi lưu xong.", "warning");
        }, {signal});

        function showMessage(message, type) {
            notice.className = "alert alert-" + type;
            notice.textContent = message;
        }
        function clearMessage() {
            notice.className = "alert d-none";
            notice.textContent = "";
        }
        function availableChecks() {
            return Array.from(page.querySelectorAll(".cart-check:not(:disabled)"));
        }
        function updateSummary() {
            const checks = availableChecks();
            const chosen = checks.filter(c => c.checked);
            selectedCount.textContent = String(chosen.length);
            selectedTotal.textContent = money(chosen.reduce((sum, c) =>
                sum + Number(c.dataset.subtotal), 0));
            selectAll.disabled = checks.length === 0;
            selectAll.checked = checks.length > 0 && chosen.length === checks.length;
            selectAll.indeterminate = chosen.length > 0 && chosen.length < checks.length;
            checkout.disabled = busy || mutationPending || stale || chosen.length === 0;
        }
        function updateControls() {
            forms.forEach(form => {
                const input = form.elements.namedItem("quantity");
                const locked = busy || mutationPending || stale || form.dataset.editable !== "true";
                input.disabled = locked;
                form.querySelector(".qty-minus").disabled = locked || Number(input.value) <= 1;
                form.querySelector(".qty-plus").disabled = locked || Number(input.value) >= Number(input.max);
            });
            updateSummary();
        }
        function applySnapshot(data) {
            if (!Array.isArray(data.items) || !Number.isFinite(Number(data.total))) {
                throw new Error("Invalid cart snapshot");
            }
            const byId = new Map(data.items.map(item => [String(item.id), item]));
            // Nếu giỏ thay đổi ở tab khác thì không tiếp tục với giao diện cũ.
            if (byId.size !== rows.length || rows.some(row => !byId.has(row.dataset.cartId))) {
                throw new Error("Cart changed in another tab");
            }
            rows.forEach(row => {
                const item = byId.get(row.dataset.cartId);
                const form = row.querySelector(".quantity-form");
                const input = form.elements.namedItem("quantity");
                input.value = item.quantity;
                input.dataset.saved = String(item.quantity);
                input.max = item.available;
                form.dataset.editable = String(item.active && item.available > 0);
                const checkbox = row.querySelector(".cart-check");
                checkbox.dataset.subtotal = String(item.subtotal);
                checkbox.disabled = !item.purchasable;
                if (!item.purchasable) checkbox.checked = false;
                row.querySelector(".cart-unit-price").textContent = money(item.price);
                row.querySelector(".cart-subtotal").textContent = money(item.subtotal);
                const stock = row.querySelector(".cart-stock-label");
                stock.className = "cart-stock-label " + (item.purchasable ? "text-success" : "text-danger");
                stock.textContent = !item.active ? "Ngừng kinh doanh" : item.available <= 0 ? "Hết hàng"
                    : item.quantity > item.available ? "Không đủ tồn kho. Còn " + item.available
                    : "Còn " + item.available + " sản phẩm";
            });
            cartTotal.textContent = money(data.total);
        }
        async function saveQuantity(form, value) {
            const input = form.elements.namedItem("quantity");
            const previous = Number(input.dataset.saved);
            if (busy || mutationPending || stale) return;
            if (!Number.isInteger(value) || value < 1 || value > Number(input.max)) {
                input.value = previous;
                showMessage("Số lượng phải từ 1 đến " + input.max + ".", "warning");
                updateControls();
                return;
            }
            if (value === previous) return;
            // Lấy dữ liệu form trước khi khóa input (disabled không được submit).
            const body = new URLSearchParams(new FormData(form));
            body.set("quantity", String(value));
            busy = true;
            clearMessage();
            input.value = value;
            updateControls();
            try {
                const response = await fetch(form.getAttribute("action"), {
                    method: "POST", credentials: "same-origin",
                    headers: {"X-Requested-With": "XMLHttpRequest", "Accept": "application/json"},
                    body: body
                });
                if (response.redirected || response.status === 401 || response.status === 403) {
                    throw new Error("Session expired");
                }
                if (!response.ok && response.status !== 409) {
                    throw new Error("Cart update failed: HTTP " + response.status);
                }
                if (!(response.headers.get("content-type") || "").includes("application/json")) {
                    throw new Error("Cart update did not return JSON");
                }
                const data = await response.json();
                if (!page.isConnected) return;
                applySnapshot(data);
                if (!data.success) {
                    showMessage("Không thể cập nhật số lượng. Vui lòng kiểm tra tồn kho.", "warning");
                }
            } catch (error) {
                if (!page.isConnected) return;
                console.error("Cart quantity update failed:", error);
                // Request có thể đã ghi DB nhưng response bị mất: không giả định đã rollback.
                input.value = previous;
                stale = true;
                showMessage("Không xác nhận được dữ liệu giỏ hàng. Vui lòng tải lại trang (hoặc đăng nhập lại) trước khi thanh toán.", "danger");
            } finally {
                busy = false;
                if (page.isConnected) updateControls();
            }
        }
        forms.forEach(form => {
            const input = form.elements.namedItem("quantity");
            form.addEventListener("submit", event => {
                event.preventDefault();
                saveQuantity(form, Number(input.value));
            });
            input.addEventListener("change", () => saveQuantity(form, Number(input.value)));
            input.addEventListener("keydown", event => {
                if (event.key === "Enter") {
                    event.preventDefault();
                    saveQuantity(form, Number(input.value));
                }
            });
            form.querySelector(".qty-minus").addEventListener("click", () =>
                saveQuantity(form, Number(input.dataset.saved) - 1));
            form.querySelector(".qty-plus").addEventListener("click", () =>
                saveQuantity(form, Number(input.dataset.saved) + 1));
        });
        // Không cho thao tác xóa hoặc checkout trong khi request cập nhật đang chạy.
        page.addEventListener("submit", event => {
            if (event.target.classList.contains("quantity-form")) return;
            if (busy || mutationPending || stale) {
                event.preventDefault();
                showMessage(stale ? "Vui lòng tải lại trang trước khi tiếp tục." : "Đang cập nhật số lượng, vui lòng thử lại sau khi lưu xong.", "warning");
            } else if (event.target.id === "selectCartForm" && !availableChecks().some(c => c.checked)) {
                event.preventDefault();
            }
        }, true);
        page.addEventListener("turbo:submit-start", event => {
            const action = event.target.elements?.namedItem("action")?.value;
            if (action !== "remove" && action !== "clear" && action !== "select") return;
            mutationPending = true;
            clearMessage();
            updateControls();
        });
        page.addEventListener("turbo:submit-end", event => {
            const action = event.target.elements?.namedItem("action")?.value;
            if (action !== "remove" && action !== "clear" && action !== "select") return;
            if (!page.isConnected) return;
            // Success will render a new cart. If the response is uncertain,
            // require a fresh read instead of repeating a possible committed POST.
            if (!event.detail.success) {
                mutationPending = false;
                stale = true;
                showMessage("Không xác nhận được kết quả. Vui lòng tải lại giỏ hàng trước khi tiếp tục.", "danger");
                updateControls();
            }
        });
        selectAll.addEventListener("change", () => {
            availableChecks().forEach(c => c.checked = selectAll.checked);
            updateSummary();
        });
        page.querySelectorAll(".cart-check").forEach(c => c.addEventListener("change", updateSummary));
        updateControls();
    })();
</script>

<%@include file="/WEB-INF/include/footer.jsp"%>
=======
<%@include file="/WEB-INF/include/order-footer.jspf"%>
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
