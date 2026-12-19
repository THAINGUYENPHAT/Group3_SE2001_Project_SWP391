<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>

<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="cart"/>
<c:set var="orderTitle" value="Giỏ hàng"/>

<%@include file="/WEB-INF/include/order-header.jspf"%>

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

<link rel="stylesheet"
      href="${pageContext.request.contextPath}/assets/css/oecs-list-standard.css?v=1">

<div class="cart-page oe-list-standard">
    <div class="container">

        <div class="d-flex justify-content-between
             align-items-center flex-wrap gap-3 mb-4">

            <div>
                <h1 class="cart-title mb-1">
                    Giỏ hàng của bạn
                </h1>

                <p class="oe-subtitle mb-0">
                    Xem và cập nhật sản phẩm trước khi đặt hàng.
                </p>
            </div>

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

        <div id="cartAjaxMessage"
             class="alert d-none"
             role="status"
             aria-live="polite">
        </div>

        <c:choose>
            <c:when test="${not empty cartItems}">
                <div class="row g-3">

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

                            <!-- FORM XÓA NHIỀU SẢN PHẨM -->

                            <form id="removeSelectedForm"
                                  method="post"
                                  action="${pageContext.request.contextPath}/cart"
                                  onsubmit="if (!document.querySelector('input[name=removeItems]:checked')) {
                                      OECSDialog.alert('Vui lòng chọn ít nhất một sản phẩm để xóa.');
                                      return false;
                                  }
                                  return OECSDialog.confirmSubmit(event, 'Xóa các sản phẩm đã chọn khỏi giỏ hàng?', {title: 'Xóa sản phẩm'});">

                                <input type="hidden"
                                       name="action"
                                       value="removeSelected">

                                <input type="hidden"
                                       name="csrfToken"
                                       value="<c:out value='${csrfToken}'/>">
                            </form>

                            <div class="table-responsive">
                                <table class="table cart-table table-hover mb-0">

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
                                        <c:forEach items="${cartItems}" var="item">
                                            <tr data-cart-id="${item.cartItemId}">

                                                <!-- CHỌN SẢN PHẨM -->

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

                                                <!-- THÔNG TIN SẢN PHẨM -->

                                                <td>
                                                    <a class="cart-product-name"
                                                       href="${pageContext.request.contextPath}/shop?action=detail&id=${item.productId}">
                                                        <c:out value="${item.displayProductName}"/>
                                                    </a>

                                                    <c:if test="${not empty item.displayVariantLabel}">
                                                        <div class="cart-variant-label">
                                                            <c:out value="${item.displayVariantLabel}"/>
                                                        </div>
                                                    </c:if>

                                                    <small class="cart-stock-label
                                                           ${item.purchasable ? 'text-success' : 'text-danger'}">

                                                        <c:choose>
                                                            <c:when test="${not item.active}">
                                                                Ngừng kinh doanh
                                                            </c:when>

                                                            <c:when test="${item.availableQuantity eq 0}">
                                                                Hết hàng
                                                            </c:when>

                                                            <c:when test="${item.quantity gt item.availableQuantity}">
                                                                Không đủ tồn kho. Còn ${item.availableQuantity}
                                                            </c:when>

                                                            <c:otherwise>
                                                                Còn ${item.availableQuantity} sản phẩm
                                                            </c:otherwise>
                                                        </c:choose>
                                                    </small>
                                                </td>

                                                <!-- ĐƠN GIÁ -->

                                                <td class="cart-price cart-unit-price">
                                                    <fmt:formatNumber
                                                        value="${item.priceAmount}"
                                                        pattern="#,##0.##"/>
                                                    ₫
                                                </td>

                                                <!-- SỐ LƯỢNG -->

                                                <td>
                                                    <form method="post"
                                                          class="quantity-form"
                                                          action="${pageContext.request.contextPath}/cart"
                                                          data-editable="${item.active and item.availableQuantity gt 0}">

                                                        <input type="hidden"
                                                               name="action"
                                                               value="update">

                                                        <input type="hidden"
                                                               name="csrfToken"
                                                               value="<c:out value='${csrfToken}'/>">

                                                        <input type="hidden"
                                                               name="cartItemId"
                                                               value="${item.cartItemId}">

                                                        <button type="button"
                                                                class="btn btn-outline-secondary btn-sm qty-minus"
                                                                aria-label="Giảm số lượng"
                                                                ${not item.active or item.availableQuantity eq 0 or item.quantity le 1 ? 'disabled' : ''}>
                                                            −
                                                        </button>

                                                        <input type="number"
                                                               name="quantity"
                                                               class="form-control form-control-sm"
                                                               min="1"
                                                               max="${item.availableQuantity}"
                                                               step="1"
                                                               value="${item.quantity}"
                                                               data-saved="${item.quantity}"
                                                               aria-label="Số lượng sản phẩm"
                                                               required
                                                               ${not item.active or item.availableQuantity eq 0 ? 'disabled' : ''}>

                                                        <button type="button"
                                                                class="btn btn-outline-secondary btn-sm qty-plus"
                                                                aria-label="Tăng số lượng"
                                                                ${not item.active or item.quantity ge item.availableQuantity ? 'disabled' : ''}>
                                                            +
                                                        </button>

                                                        <noscript>
                                                            <button type="submit"
                                                                    class="btn btn-outline-primary btn-sm">
                                                                Lưu
                                                            </button>
                                                        </noscript>
                                                    </form>
                                                </td>

                                                <!-- THÀNH TIỀN -->

                                                <td class="cart-price cart-subtotal">
                                                    <fmt:formatNumber
                                                        value="${item.subtotal}"
                                                        pattern="#,##0.##"/>
                                                    ₫
                                                </td>

                                                <!-- XÓA SẢN PHẨM -->

                                                <td>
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
                                 align-items-center flex-wrap gap-2 p-3 border-top">

                                <form method="post"
                                      action="${pageContext.request.contextPath}/cart"
                                      onsubmit="return OECSDialog.confirmSubmit(event, 'Bạn có muốn xóa toàn bộ giỏ hàng?', {title: 'Xóa giỏ hàng'});">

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

                    <!-- TÓM TẮT GIỎ HÀNG -->

                    <div class="col-lg-3">
                        <div class="cart-panel cart-summary">

                            <h5 class="fw-bold mb-4">
                                Tóm tắt giỏ hàng
                            </h5>

                            <div class="d-flex justify-content-between mb-3">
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

                            <div class="d-flex justify-content-between mb-3">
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

                            <h4 class="cart-price" id="selectedTotal">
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

                    <i class="bi bi-cart-x text-secondary display-3"></i>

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

<%@include file="/WEB-INF/include/order-footer.jspf"%>
