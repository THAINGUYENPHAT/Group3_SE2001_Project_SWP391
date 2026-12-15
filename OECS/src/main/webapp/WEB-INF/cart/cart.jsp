<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<%@include file="/WEB-INF/include/header.jsp"%>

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
        min-width: 130px;
    }

    .quantity-form input {
        width: 75px;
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

                                            <tr>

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

                                                    <c:choose>

                                                        <c:when test="${not item.active}">

                                                            <small class="text-danger">

                                                                Ngừng kinh doanh

                                                            </small>

                                                        </c:when>

                                                        <c:when test="${item.availableQuantity eq 0}">

                                                            <small class="text-danger">

                                                                Hết hàng

                                                            </small>

                                                        </c:when>

                                                        <c:when test="${item.quantity gt item.availableQuantity}">

                                                            <small class="text-danger">

                                                                Không đủ tồn kho.
                                                                Còn ${item.availableQuantity}

                                                            </small>

                                                        </c:when>

                                                        <c:otherwise>

                                                            <small class="text-success">

                                                                Còn ${item.availableQuantity}
                                                                sản phẩm

                                                            </small>

                                                        </c:otherwise>

                                                    </c:choose>

                                                </td>

                                                <!-- PRICE -->

                                                <td class="cart-price">

                                                    <fmt:formatNumber
                                                        value="${item.priceAmount}"
                                                        pattern="#,##0.##"/>

                                                    ₫

                                                </td>

                                                <!-- QUANTITY -->

                                                <td>

                                                    <c:choose>

                                                        <c:when test="${item.active and item.availableQuantity gt 0}">

                                                            <form method="post"
                                                                  class="quantity-form"
                                                                  action="${pageContext.request.contextPath}/cart">

                                                                <input type="hidden"
                                                                       name="action"
                                                                       value="update">

                                                                <input type="hidden"
                                                                       name="csrfToken"
                                                                       value="<c:out value='${csrfToken}'/>">

                                                                <input type="hidden"
                                                                       name="cartItemId"
                                                                       value="${item.cartItemId}">

                                                                <input type="number"
                                                                       name="quantity"
                                                                       class="form-control form-control-sm"
                                                                       min="1"
                                                                       max="${item.availableQuantity}"
                                                                       step="1"
                                                                       value="${item.quantity}"
                                                                       aria-label="Số lượng sản phẩm"
                                                                       required>

                                                                <button type="submit"
                                                                        class="btn btn-outline-primary btn-sm">

                                                                    Lưu

                                                                </button>

                                                            </form>

                                                        </c:when>

                                                        <c:otherwise>

                                                            ${item.quantity}

                                                        </c:otherwise>

                                                    </c:choose>

                                                </td>

                                                <!-- SUBTOTAL -->

                                                <td class="cart-price">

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

                                <strong>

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

<script>

    document.addEventListener("DOMContentLoaded", function () {

        const selectAll =
                document.getElementById("selectAll");

        const selectedTotal =
                document.getElementById("selectedTotal");

        const selectedCount =
                document.getElementById("selectedCount");

        const checkboxes = Array.from(
                document.querySelectorAll(
                        ".cart-check:not(:disabled)"
                        )
                );

        if (!selectAll
                || !selectedTotal
                || !selectedCount) {

            return;
        }

        const formatter = new Intl.NumberFormat(
                "vi-VN",
                {
                    maximumFractionDigits: 2
                }
        );

        function updateSummary() {

            let total = 0;

            let count = 0;

            checkboxes.forEach(function (checkbox) {

                if (checkbox.checked) {

                    total += Number(
                            checkbox.dataset.subtotal
                            ) || 0;

                    count++;
                }
            });

            selectedCount.textContent =
                    String(count);

            selectedTotal.textContent =
                    formatter.format(total) + " ₫";

            selectAll.disabled =
                    checkboxes.length === 0;

            selectAll.checked =
                    checkboxes.length > 0
                    && count === checkboxes.length;

            selectAll.indeterminate =
                    count > 0
                    && count < checkboxes.length;
        }

        selectAll.addEventListener(
                "change",
                function () {

                    checkboxes.forEach(function (checkbox) {

                        checkbox.checked =
                                selectAll.checked;
                    });

                    updateSummary();
                }
        );

        checkboxes.forEach(function (checkbox) {

            checkbox.addEventListener(
                    "change",
                    updateSummary
                    );
        });

        updateSummary();

    });

</script>

<%@include file="/WEB-INF/include/footer.jsp"%>