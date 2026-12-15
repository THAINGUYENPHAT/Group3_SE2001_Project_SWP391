<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="checkoutComplete" value="${true}"/>
<c:set var="paid" value="${order.paymentStatus eq 'PAID'}"/>
<c:set var="shipping" value="${empty order.shippingFee ? 0 : order.shippingFee}"/>
<c:set var="discount" value="${empty order.discountAmount ? 0 : order.discountAmount}"/>
<c:set var="subtotal" value="${order.totalAmount + discount - shipping}"/>
<!doctype html>
<html lang="vi">
    <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>Đặt hàng thành công · OECS</title>
        <link rel="stylesheet" href="${ctx}/assets/vendor/bootstrap-icons/bootstrap-icons.min.css">
        <link rel="stylesheet" href="${ctx}/assets/css/checkout.css">
        <link rel="stylesheet" href="${ctx}/assets/css/order-success.css">
        <script defer src="${ctx}/assets/js/order-success.js"></script>
        <style>
            .success-product-title {
                font-size: 22px;
                font-weight: 700;
                color: #14223b;
                line-height: 1.4;
                margin-top: 20px;
                overflow-wrap: anywhere;
            }

            .success-product-quantity {
                font-size: 14px;
                color: #64748b;
                margin-top: 4px;
                margin-bottom: 12px;
            }
        </style>
    </head>
    <body>
        <%@ include file="checkout-header.jspf" %>
        <main class="success-page">
            <article>
                <%-- Order confirmation and current fulfillment status --%>
                <div class="hero">
                    <img src="${ctx}/assets/images/order-success.svg" class="art" alt="" width="430" height="225">
                    <div>
                        <h1>Đặt hàng thành công!</h1>
                        <p>Cảm ơn bạn đã mua sắm tại OECS.</p>
                        <c:if test="${not empty productTitle}">
                            <div class="success-product-title">
                                <c:out value="${productTitle}"/>
                            </div>

                            <div class="success-product-quantity">
                                Số lượng: ${totalQuantity} sản phẩm
                            </div>
                        </c:if>
                        <div class="meta">
                            <div class="order-id">
                                Đơn hàng <strong>#<span id="orderNumber">${order.orderId}</span></strong>
                                <button type="button" id="copyOrder" aria-label="Sao chép mã đơn hàng" title="Sao chép mã đơn hàng">
                                    <i class="bi bi-copy" aria-hidden="true"></i>
                                </button>
                            </div>
                            <span class="order-state ${orderStatus eq 'PENDING_CONFIRMATION' ? 'waiting' : ''}">
                                <c:out value="${orderStatusLabel}"/>
                            </span>
                        </div>
                    </div>
                </div>

                <div class="order-body">
                    <div class="shipping-info">
                        <h2><i class="bi bi-geo-alt" aria-hidden="true"></i>Thông tin giao hàng</h2>
                        <p class="recipient">
                            <c:out value="${order.recipientName}"/>
                            <span><c:out value="${order.recipientPhone}"/></span>
                        </p>
                        <p class="destination"><c:out value="${order.shippingAddress}"/></p>

                        <h2><i class="bi bi-credit-card" aria-hidden="true"></i>Phương thức thanh toán</h2>
                        <p>
                            <c:choose>
                                <c:when test="${order.paymentMethod eq 'COD'}">Thanh toán khi nhận hàng (COD)</c:when>
                                <c:otherwise><c:out value="${order.paymentMethod}"/></c:otherwise>
                            </c:choose>
                            <c:if test="${paid or order.totalAmount eq 0}">
                                <strong class="settled">Không còn số tiền cần thanh toán.</strong>
                            </c:if>
                        </p>
                    </div>

                    <%-- Use the amounts recorded at checkout, including any discount. --%>
                    <div class="summary">
                        <h2><i class="bi bi-receipt" aria-hidden="true"></i>Tóm tắt đơn hàng</h2>
                        <dl>
                            <div>
                                <dt>Tiền hàng</dt>
                                <dd><fmt:formatNumber value="${subtotal}" maxFractionDigits="0"/> ₫</dd>
                            </div>
                            <div>
                                <dt>Phí vận chuyển</dt>
                                <dd><fmt:formatNumber value="${shipping}" maxFractionDigits="0"/> ₫</dd>
                            </div>
                            <div>
                                <dt>Giảm giá</dt>
                                <dd class="discount"><c:if test="${discount gt 0}">−</c:if><fmt:formatNumber value="${discount}" maxFractionDigits="0"/> ₫</dd>
                                </div>
                                <div class="grand-total">
                                    <dt>Tổng thanh toán</dt>
                                    <dd><fmt:formatNumber value="${order.totalAmount}" maxFractionDigits="0"/> ₫</dd>
                            </div>
                        </dl>
                    </div>
                </div>

                <div class="actions">
                    <div class="placed-at">
                        <i class="bi bi-clock" aria-hidden="true"></i>
                        Đặt lúc <fmt:formatDate value="${order.createdAt}" pattern="HH:mm · dd/MM/yyyy"/>
                    </div>
                    <a class="btn shop" href="${ctx}/shop">
                        <i class="bi bi-bag" aria-hidden="true"></i> Tiếp tục mua sắm
                    </a>
                    <a class="btn view-order" id="viewOrder" href="${ctx}/my-orders/detail?id=${order.orderId}">
                        Xem chi tiết đơn hàng <i class="bi bi-arrow-right" aria-hidden="true"></i>
                    </a>
                </div>
            </article>
            <a class="back" href="${ctx}/cart"><i class="bi bi-cart" aria-hidden="true"></i> Về giỏ hàng</a>
        </main>

        <%-- Quick view. The detail link also works without JavaScript. --%>
        <c:if test="${not empty orderItems}">
            <dialog id="orderPreview" aria-labelledby="previewTitle">
                <div class="row">
                    <h2 id="previewTitle">Đơn hàng #${order.orderId}</h2>
                    <form method="dialog">
                        <button type="submit" aria-label="Đóng"><i class="bi bi-x-lg" aria-hidden="true"></i></button>
                    </form>
                </div>
                <span class="order-state ${orderStatus eq 'PENDING_CONFIRMATION' ? 'waiting' : ''}">
                    <c:out value="${orderStatusLabel}"/>
                </span>
                <c:forEach var="item" items="${orderItems}">
                    <div class="preview-item">
                        <c:set var="photo" value="${empty item.imageUrl ? 'assets/images/checkout-parcel.svg' : item.imageUrl}"/>
                        <img src="${ctx}/<c:out value='${photo}'/>" width="62" height="62" loading="lazy" alt="">
                        <div>
                            <strong><c:out value="${item.productName}"/></strong>
                            <small><c:out value="${item.variantLabel}"/></small>
                            <small>Số lượng: ${item.quantity}</small>
                        </div>
                        <strong><fmt:formatNumber value="${item.price * item.quantity}" maxFractionDigits="0"/> ₫</strong>
                    </div>
                </c:forEach>
                <div class="row preview-total">
                    <span>Tổng thanh toán</span>
                    <strong><fmt:formatNumber value="${order.totalAmount}" maxFractionDigits="0"/> ₫</strong>
                </div>
                <a class="primary" href="${ctx}/my-orders/detail?id=${order.orderId}">Theo dõi đơn hàng</a>
                <form method="dialog"><button class="dismiss" type="submit">Quay lại</button></form>
            </dialog>
        </c:if>
        <div id="copyStatus" role="status" aria-live="polite"></div>
    </body>
</html>
