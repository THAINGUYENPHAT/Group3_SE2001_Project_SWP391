<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!doctype html>
<html lang="vi">
    <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Xác nhận đơn hàng · OECS</title>
<<<<<<< HEAD
        <link rel="stylesheet" href="${ctx}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css" data-turbo-track="dynamic">
        <link rel="stylesheet" href="${ctx}/assets/css/checkout.css?v=2" data-turbo-track="dynamic">
        <meta name="turbo-root" content="${ctx}/">
        <meta name="turbo-cache-control" content="no-cache">
        <meta name="turbo-prefetch" content="false">
        <script defer src="${ctx}/assets/js/bootstrap.bundle.js"></script>
        <script defer src="${ctx}/assets/js/checkout.js?v=4"></script>
        <script type="module" src="${ctx}/assets/js/oecs-navigation.js?v=6" data-turbo-track="reload"></script>
    </head>
    <body data-turbo="false" data-oecs-context-path="${ctx}">
=======
        <link rel="stylesheet" href="${ctx}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css">
        <link rel="stylesheet" href="${ctx}/assets/css/checkout.css?v=2">
        <script type="module" src="${ctx}/assets/js/navigation.js?v=2"></script>
    </head>
    <body>
        <span hidden data-order-page="checkout" data-layout="checkout" data-account="${sessionScope.loggedInUser.accountId}"></span>
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
        <%@ include file="checkout-header.jspf" %>
        <main class="wrap">
            <p id="checkoutNavigationNotice" class="notice danger" role="alert" hidden></p>
            <div class="row title">
                <h1>Xác nhận đơn hàng</h1>
                <a href="${ctx}/cart"><i class="bi bi-arrow-left"></i> Về giỏ hàng</a>
            </div>
            <c:if test="${not empty orderingRestriction}">
                <p class="notice danger" role="alert"><c:out value="${orderingRestriction}"/></p>
            </c:if>
            <c:if test="${not empty sessionScope.checkoutError}">
                <p class="notice danger" role="alert"><c:out value="${sessionScope.checkoutError}"/></p>
                <c:remove var="checkoutError" scope="session"/>
            </c:if>
            <c:if test="${not empty sessionScope.checkoutMessage}">
                <p class="notice green" role="status"><c:out value="${sessionScope.checkoutMessage}"/></p>
                <c:remove var="checkoutMessage" scope="session"/>
            </c:if>

            <div class="layout">
                <div class="stack">
                    <%-- UC-8.1 / BR-09: Delivery Address --%>
                    <section>
                        <div class="row">
                            <h2><i class="bi bi-geo-alt"></i>Địa chỉ giao hàng</h2>
                            <c:if test="${not empty addresses}">
                                <button class="link" id="changeAddress">Thay đổi <i class="bi bi-chevron-right"></i></button>
                                </c:if>
                        </div>
                        <c:choose>
                            <c:when test="${empty selectedAddress}">
                                <p>Thêm địa chỉ giao hàng để tiếp tục đặt hàng.</p>
                                <button class="link" id="addAddress"><i class="bi bi-plus-lg"></i> Thêm địa chỉ</button>
                            </c:when>
                            <c:otherwise>
                                <div id="recipient" aria-live="polite">
                                    <div class="person">
                                        <strong><c:out value="${selectedAddress.recipientName}"/></strong>
                                        <span class="phone"><c:out value="${selectedAddress.phoneNumber}"/></span>
                                        <span class="tag" ${selectedAddress.defaultAddress ? '' : 'hidden'}>Mặc định</span>
                                    </div>
                                    <p class="address"><c:out value="${selectedAddress.addressLine}"/></p>
                                </div>
                            </c:otherwise>
                        </c:choose>
                    </section>

                    <%-- UC-8.1 / BR-07: Order Items selected in CartServlet --%>
                    <section>
                        <c:set var="quantity" value="0"/>
                        <c:forEach items="${cartItems}" var="item">
                            <c:set var="quantity" value="${quantity + item.quantity}"/>
                        </c:forEach>
                        <h2><i class="bi bi-bag"></i>Sản phẩm đặt mua <span id="count">(${quantity})</span></h2>
                        <div id="items">
                            <c:forEach items="${cartItems}" var="item">
                                <div class="item">
                                    <div class="thumbnail">
                                        <i class="bi bi-box-seam" aria-hidden="true"></i>
                                        <c:if test="${not empty item.imageUrl}">
                                            <img src="${ctx}/${fn:escapeXml(item.imageUrl)}" alt="">
                                        </c:if>
                                    </div>
                                    <div>
                                        <strong><c:out value="${item.productName}"/></strong>
                                        <small><c:out value="${item.variantLabel}"/></small>
                                        <c:if test="${item.quantity > 1}">
                                            <small>Đơn giá <fmt:formatNumber value="${item.priceAmount}" maxFractionDigits="0"/> ₫</small>
                                        </c:if>
                                    </div>
                                    <div class="item-payment">
                                        <span class="item-quantity">
                                            Số lượng: ${item.quantity}
                                        </span>

                                        <strong class="item-total">
                                            <fmt:formatNumber
                                                value="${item.subtotal}"
                                                maxFractionDigits="0"/> ₫
                                        </strong>
                                    </div>
                                </div>
                            </c:forEach>
                        </div>
                    </section>

                    <%-- BR-09: Payment Method. Both radios belong to orderForm. --%>
                    <section>
                        <h2 id="paymentTitle"><i class="bi bi-credit-card"></i>Phương thức thanh toán</h2>
                        <div class="methods" role="radiogroup" aria-labelledby="paymentTitle">
                            <label class="choice">
                                <input name="paymentMethod" type="radio" value="COD" form="orderForm" checked>
                                <i class="bi bi-cash-stack cash"></i>
                                <span><strong>Tiền mặt (COD)</strong><small>Trả khi nhận hàng</small></span>
                            </label>
                            <label class="choice">
                                <input name="paymentMethod" type="radio" value="VNPAY" form="orderForm"
                                       ${vnpayAvailable ? '' : 'disabled'}>
                                <i class="bi bi-qr-code-scan qr"></i>
                                <span>
                                    <strong><span class="vn">VN</span><span class="pay">PAY</span></strong>
                                    <small>${vnpayAvailable ? 'Quét QR hoặc dùng thẻ' : 'Tạm thời không khả dụng'}</small>
                                </span>
                            </label>
                        </div>
                        <%-- UC-10 / BR-51: Payment deadline starts at order creation. --%>
                        <p id="deadline" hidden><i class="bi bi-clock"></i>
                            Thanh toán trong <strong>10 phút</strong> kể từ khi đặt hàng. Thử lại không gia hạn thời gian.
                        </p>
                    </section>
                </div>

                <%-- Order Summary: amounts are calculated by OrderService. --%>
                <aside>
                    <section class="receipt">
                        <div class="banner">
                            <h2>Tóm tắt đơn hàng</h2>
                            <img width="148" height="94" src="${ctx}/assets/images/checkout-parcel.svg" alt="">
                        </div>
                        <button class="row voucher" data-open="voucherDialog">
                            <i class="bi bi-ticket-perforated"></i>
                            <span id="code"><c:out value="${empty appliedVoucher ? 'Mã giảm giá' : appliedVoucher.code}"/></span>
                            <span id="changeCode">${empty appliedVoucher ? 'Chọn mã' : 'Đổi mã'}</span>
                            <i class="bi bi-chevron-right"></i>
                        </button>
                        <div class="costs">
                            <div class="row"><span>Tạm tính</span>
                                <strong><fmt:formatNumber value="${subtotal}" maxFractionDigits="0"/> ₫</strong>
                            </div>
                            <div class="row">
                                <span>Phí vận chuyển
                                    <button class="info" aria-label="Cách tính phí vận chuyển" data-open="shippingDialog">
                                        <i class="bi bi-info-circle"></i>
                                    </button>
                                </span>
                                <c:choose>
                                    <c:when test="${shippingFee == 0}"><strong class="green">Miễn phí</strong></c:when>
                                    <c:otherwise><strong><fmt:formatNumber value="${shippingFee}" maxFractionDigits="0"/> ₫</strong></c:otherwise>
                                </c:choose>
                            </div>
                            <div class="row"><span>Giảm giá</span>
                                <strong class="${discount > 0 ? 'green' : ''}">${discount > 0 ? '−' : ''}<fmt:formatNumber value="${discount}" maxFractionDigits="0"/> ₫</strong>
                            </div>
                        </div>
                        <div class="row total">Tổng thanh toán
                            <strong><fmt:formatNumber value="${totalAmount}" maxFractionDigits="0"/> ₫</strong>
                        </div>

                        <%-- UC-8.1: Place Order -> CheckoutServlet.doPost -> placeOrder --%>
                        <form data-turbo="false" id="orderForm" action="${ctx}/checkout" method="post">
                            <input type="hidden" name="action" value="placeOrder">
                            <input type="hidden" name="checkoutToken" value="${fn:escapeXml(sessionScope.checkoutToken)}">
                            <input type="hidden" name="addressId" id="orderAddressId" value="${selectedAddress.addressId}">
                            <button type="submit" class="primary" id="placeOrderButton"
                                    ${not placeOrderEnabled or empty selectedAddress ? 'disabled' : ''}>
                                <span>Đặt hàng</span><i class="bi bi-arrow-right"></i>
                            </button>
                        </form>
                        <small class="safety"><i class="bi bi-shield-check"></i>
                            ${empty selectedAddress ? 'Vui lòng thêm địa chỉ giao hàng' : 'Kiểm tra thông tin trước khi đặt hàng'}
                        </small>
                    </section>
                    <details>
                        <summary><i class="bi bi-info-circle"></i>Quy định đặt và hủy đơn<i class="bi bi-chevron-down"></i></summary>
                        <p>Mỗi đơn tối đa 5 sản phẩm. Nếu hủy hơn 5 sản phẩm trong 7 ngày, bạn sẽ bị khóa đặt hàng lần lượt 3 ngày, 7 ngày và vĩnh viễn.</p>
                    </details>
                </aside>
            </div>
        </main>

        <%-- BR-10, BR-11, BR-44: Apply Voucher / Remove Voucher --%>
        <dialog id="voucherDialog" aria-labelledby="voucherTitle">
            <div class="row">
                <h2 id="voucherTitle">Chọn mã giảm giá</h2>
                <button aria-label="Đóng" data-close>×</button>
            </div>
            <form id="voucherForm" action="${ctx}/checkout" method="post">
                <input type="hidden" name="checkoutToken" value="${fn:escapeXml(sessionScope.checkoutToken)}">
                <c:if test="${empty availableVouchers}">
                    <p>Chưa có mã giảm giá phù hợp với đơn hàng này.</p>
                </c:if>
                <c:forEach items="${availableVouchers}" var="voucher">
                    <label class="choice">
                        <input type="radio" name="voucherCode" value="${fn:escapeXml(voucher.code)}" required
                               ${not empty appliedVoucher and voucher.voucherId == appliedVoucher.voucherId ? 'checked' : ''}>
                        <span>
                            <strong><c:out value="${voucher.code}"/></strong>
                            <small>
                                Giảm <fmt:formatNumber value="${voucher.discountValue}"/>${voucher.discountType == 'PERCENT' ? '%' : ' ₫'}
                                <c:if test="${voucher.discountType == 'PERCENT' and not empty voucher.maxDiscount}">
                                    (tối đa <fmt:formatNumber value="${voucher.maxDiscount}"/> ₫)
                                </c:if>
                                · Đơn từ <fmt:formatNumber value="${voucher.minOrderValue}"/> ₫
                            </small>
                        </span>
                    </label>
                </c:forEach>
                <c:if test="${not empty availableVouchers}">
                    <button class="primary" type="submit" name="action" value="applyVoucher">Áp dụng mã</button>
                </c:if>
                <c:if test="${not empty appliedVoucher}">
                    <button class="danger" type="submit" name="action" value="removeVoucher" formnovalidate>Bỏ mã giảm giá</button>
                </c:if>
            </form>
        </dialog>
        <dialog id="shippingDialog" aria-labelledby="shippingTitle">
            <div class="row">
                <h2 id="shippingTitle">Phí vận chuyển</h2>
                <button aria-label="Đóng" data-close>×</button>
            </div>
            <p>Miễn phí khi tiền hàng trước giảm giá từ 5.000.000 ₫. Các đơn còn lại có phí vận chuyển 30.000 ₫.</p>
        </dialog>

        <%-- Select Address / Edit Address / Delete Address via checkout.js --%>
        <dialog id="addressDialog" aria-labelledby="addressTitle">
            <div class="row">
                <h2 id="addressTitle">Địa chỉ giao hàng</h2>
                <button aria-label="Đóng" data-close>×</button>
            </div>
            <p class="danger" role="alert" hidden></p>
            <form data-turbo="false" id="addressForm" action="${ctx}/checkout" method="post">
                <input type="hidden" name="action" value="selectAddress">
                <input type="hidden" name="addressActionToken" value="${fn:escapeXml(sessionScope.addressActionToken)}">
                <c:forEach items="${addresses}" var="address">
                    <div class="address-option">
                        <label class="choice">
                            <input type="radio" name="addressId" value="${address.addressId}" required
                                   ${address.addressId == selectedAddress.addressId ? 'checked' : ''}>
                            <span>
                                <span class="person">
                                    <strong><c:out value="${address.recipientName}"/></strong>
                                    <span class="phone"><c:out value="${address.phoneNumber}"/></span>
                                    <span class="tag" ${address.defaultAddress ? '' : 'hidden'}>Mặc định</span>
                                </span>
                                <span class="address"><c:out value="${address.addressLine}"/></span>
                            </span>
                        </label>
                        <div class="row">
                            <button class="link" type="button" data-edit>Sửa</button>
                            <button class="danger" type="button" data-delete
                                    ${address.addressId == selectedAddress.addressId ? 'hidden' : ''}>Xóa</button>
                        </div>
                    </div>
                </c:forEach>
                <button class="link" type="button" id="newAddress"><i class="bi bi-plus-lg"></i> Thêm địa chỉ</button>
                <small>Địa chỉ được xác nhận sẽ là địa chỉ mặc định cho lần mua sau.</small>
                <button class="primary" type="submit">Dùng địa chỉ này</button>
            </form>
        </dialog>

        <%-- Add Address and Edit Address share the same fields. --%>
        <dialog id="addressEditor" aria-labelledby="editTitle">
            <div class="row">
                <h2 id="editTitle">Thêm địa chỉ</h2>
                <button aria-label="Đóng" data-close>×</button>
            </div>
            <p class="danger" role="alert" hidden></p>
            <form id="editorForm" action="${ctx}/checkout" method="post">
                <input type="hidden" name="action" value="addAddress">
                <input type="hidden" name="addressAddToken" value="${fn:escapeXml(sessionScope.addressAddToken)}">
                <label>Họ và tên
                    <input name="recipientName" autocomplete="name" maxlength="100" required>
                </label>
                <label>Số điện thoại
                    <input name="phoneNumber" type="tel" autocomplete="tel" pattern="[0-9]{9,11}"
                           title="Nhập từ 9 đến 11 chữ số" maxlength="11" required>
                </label>
                <label>Địa chỉ chi tiết
                    <textarea name="addressLine" autocomplete="street-address" rows="3" required></textarea>
                </label>
                <button class="primary" type="submit">Lưu địa chỉ</button>
            </form>
        </dialog>
    </body>
</html>
