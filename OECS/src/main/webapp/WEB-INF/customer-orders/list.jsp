<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="orders"/>
<c:set var="orderTitle" value="Đơn hàng của tôi"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>

<fmt:setLocale value="vi_VN"/>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<style>
    #my-orders {
        max-width: 1120px;
        margin: 10px auto 48px;
        color: #14223b;
        --blue: #205be7;
        --line: #dfe5ee;
    }

    #my-orders .panel {
        background: white;
        border: 1px solid var(--line);
        border-radius: 16px;
    }

    #my-orders .bar {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 12px;
        flex-wrap: wrap;
    }

    #my-orders .btn {
        min-height: 44px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        border-radius: 9px;
        font-weight: 600;
    }

    #my-orders .btn-primary {
        --bs-btn-bg: var(--blue);
        --bs-btn-border-color: var(--blue);
        --bs-btn-hover-bg: #1744b0;
    }

    #my-orders .filters {
        display: flex;
        flex-wrap: wrap;
        border-bottom: 1px solid var(--line);
    }

    #my-orders .filters a {
        flex: 1 0 auto;
        padding: 16px 10px;
        text-align: center;
        font-size: 14px;
        color: #52617a;
        text-decoration: none;
        border-bottom: 3px solid transparent;
    }

    #my-orders .filters span {
        background: #f0f3f8;
        padding: 3px 7px;
        border-radius: 12px;
        font-size: 12px;
    }

    #my-orders .filters a:hover,
    #my-orders .filters a[aria-current="page"] {
        color: var(--blue);
        border-color: var(--blue);
        font-weight: 600;
    }

    #my-orders .state {
        display: inline-flex;
        align-items: center;
        gap: 8px;
        padding: 6px 12px;
        border-radius: 20px;
        font-size: 14px;
        font-weight: 600;
        color: #194bb8;
        background: #edf4ff;
    }

    #my-orders .state::before {
        content: "";
        width: 8px;
        height: 8px;
        background: currentColor;
        border-radius: 50%;
    }

    #my-orders .PENDING_CONFIRMATION,
    #my-orders .PENDING,
    #my-orders .review {
        color: #874500;
        background: #fff2d7;
    }

    #my-orders .PENDING_PAYMENT {
        color: #a33710;
        background: #fff0e8;
    }

    #my-orders .SHIPPING {
        color: #6635a4;
        background: #f2ecff;
    }

    #my-orders .COMPLETED,
    #my-orders .DELIVERED {
        color: #056344;
        background: #e1f8ef;
    }

    #my-orders .CANCELLED,
    #my-orders .EXPIRED,
    #my-orders .RETURNED {
        color: #475569;
        background: #eef1f6;
    }

    #my-orders .form-select {
        min-height: 44px;
    }

    #my-orders .product {
        display: grid;
        grid-template-columns: 68px minmax(0, 1fr) auto;
        align-items: center;
        gap: 14px;
    }

    #my-orders .photo {
        display: grid;
        place-items: center;
        height: 68px;
        background: #f7f9fc;
        border-radius: 10px;
    }

    #my-orders .photo img {
        width: 100%;
        height: 68px;
        object-fit: contain;
        border-radius: inherit;
    }

    #my-orders .price {
        font-variant-numeric: tabular-nums;
    }

    /* Keep per-item quantities and unit prices distinct from the order total. */
    #my-orders .item-pricing {
        display: flex;
        align-items: center;
        text-align: center;
        margin: 0;
    }

    #my-orders .item-pricing dt {
        color: #52617a;
        font-size: 14px;
        font-weight: 500;
    }

    #my-orders .item-pricing dd {
        margin: 3px 0 0;
        font-weight: 700;
        white-space: nowrap;
    }

    #my-orders .unit-price {
        min-width: 155px;
        padding-left: 24px;
        margin-left: 24px;
        border-left: 1px solid var(--line);
        text-align: right;
    }

    #my-orders .order-total strong {
        font-size: 1.3rem;
        color: #1749bc;
        white-space: nowrap;
    }

    #my-orders .actions .btn {
        padding: 10px 18px;
        gap: 10px;
        font-size: 15px;
    }

    #my-orders .actions .btn-outline-primary {
        --bs-btn-color: #1749bc;
        --bs-btn-border-color: #aac1eb;
        --bs-btn-hover-bg: #eff5ff;
        --bs-btn-hover-color: #1749bc;
    }

    #my-orders :focus-visible {
        outline: 3px solid var(--blue);
        outline-offset: 2px;
    }

    @media (max-width: 380px) {
        .app-header .brand-logo-header .flex-column {
            display: none !important;
        }
    }

    @media (max-width: 767px) {
        #my-orders .state {
            font-size: 13px;
            padding: 6px 9px;
            gap: 6px;
        }

        #my-orders .product {
            grid-template-columns: 56px minmax(0, 1fr);
            gap: 12px;
        }

        #my-orders .item-pricing {
            grid-column: 1 / -1;
            justify-content: space-between;
            text-align: left;
        }

        #my-orders .unit-price {
            min-width: 0;
            margin-left: 8px;
            padding: 0;
            border: 0;
        }

        #my-orders .order-total {
            display: flex;
            align-items: center;
            justify-content: space-between;
            width: 100%;
        }

        #my-orders .photo,
        #my-orders .photo img {
            height: 56px;
        }

        #my-orders .actions {
            width: 100%;
        }

        #my-orders .actions a {
            flex: 1;
        }

        #my-orders .actions .btn {
            padding-inline: 6px;
        }
    }
</style>

<section id="my-orders" aria-labelledby="orders-title">

    <%-- 1. Page heading --%>

    <div class="bar mb-4">

        <h1 id="orders-title" class="h3 fw-bold mb-0">
            Đơn hàng của tôi
        </h1>

        <div class="d-flex flex-wrap gap-2">
            <a class="btn btn-outline-primary" href="${ctx}/return-exchange?view=list">
                 Yêu cầu trả hàng của tôi
            </a>
        </div>

    </div>

    <%-- 2. Session messages --%>

    <c:if test="${not empty orderingRestriction}">
        <div class="alert alert-warning" role="alert">
            <c:out value="${orderingRestriction}"/>
        </div>
    </c:if>

    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.successMessage}">

        <div class="alert alert-success" role="status">
            <c:out value="${sessionScope.successMessage}"/>
        </div>

        <c:remove var="successMessage" scope="session"/>

    </c:if>

    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.errorMessage}">

        <div class="alert alert-danger" role="alert">
            <c:out value="${sessionScope.errorMessage}"/>
        </div>

        <c:remove var="errorMessage" scope="session"/>

    </c:if>

    <%-- 3. UC-8.2: Filter orders by status --%>

    <div class="panel">

        <nav class="filters d-none d-xl-flex"
             aria-label="Lọc theo trạng thái">

            <c:forEach var="tab" items="${tabs}">

                <c:url var="tabUrl" value="/my-orders">
                    <c:param name="status" value="${tab.key}"/>
                    <c:param name="q" value="${query}"/>
                </c:url>

                <a href="<c:out value='${tabUrl}'/>"
                   aria-current="${activeTab eq tab.key ? 'page' : 'false'}">

                    <c:out value="${tab.value}"/>

                    <span>${tabCounts[tab.key]}</span>

                </a>

            </c:forEach>

        </nav>

        <%-- 4. Search orders through CustomerOrderServlet --%>

        <form method="get"
              action="${ctx}/my-orders"
              class="p-3"
              role="search">

            <%-- Mobile status filter --%>

            <select name="status"
                    class="form-select d-xl-none mb-2"
                    aria-label="Trạng thái đơn hàng">

                <c:forEach var="tab" items="${tabs}">

                    <option value="${tab.key}"
                            ${activeTab eq tab.key ? 'selected' : ''}>

                        <c:out value="${tab.value}"/>
                        (${tabCounts[tab.key]})

                    </option>

                </c:forEach>

            </select>

            <div class="d-flex gap-2">

                <input type="search"
                       name="q"
                       class="form-control"
                       maxlength="100"
                       value="<c:out value='${query}'/>"
                       aria-label="Tìm theo mã đơn, tên sản phẩm hoặc SKU"
                       placeholder="Mã đơn, tên, SKU">

                <button type="submit"
                        class="btn btn-primary px-4">
                    Tìm
                </button>

            </div>

        </form>

    </div>

    <%-- 5. Search results --%>

    <div class="bar my-3 small text-secondary">

        <span>
            <strong>${resultCount}</strong> đơn hàng
        </span>

        <c:choose>

            <c:when test="${not empty query}">

                <a href="${ctx}/my-orders?status=${activeTab}">
                    Xóa tìm kiếm
                </a>

            </c:when>

            <c:otherwise>
                Mới nhất trước
            </c:otherwise>

        </c:choose>

    </div>

    <%-- 6. Empty order list --%>

    <c:if test="${empty orders}">

        <div class="panel text-center py-5 px-3">

            <h2 class="h5">
                ${empty query
                  ? 'Chưa có đơn hàng ở mục này'
                  : 'Không tìm thấy đơn hàng'}
            </h2>

            <c:if test="${not empty query or activeTab ne 'ALL'}">

                <a href="${ctx}/my-orders"
                   class="btn btn-outline-primary mt-2">
                    Xem tất cả đơn
                </a>

            </c:if>

        </div>

    </c:if>

    <%-- 7. UC-8.2: Display customer orders --%>

    <jsp:useBean id="paymentClock" class="java.util.Date" scope="page"/>
    <c:forEach var="order" items="${orders}">
        <%-- UC-10 (BR-17, BR-18): Only show payment while the original deadline is open. --%>
        <c:set var="awaitingPayment" value="${order.orderStatus eq 'PENDING_PAYMENT'
                and order.paymentMethod eq 'VNPAY' and order.totalAmount gt 0 and order.paymentStatus ne 'PAID'}"/>
        <c:set var="verifyingPayment" value="${awaitingPayment and (order.paymentStatus eq 'PENDING'
                or empty order.paymentExpiresAt or order.paymentExpiresAt.time le paymentClock.time)}"/>
        <c:set var="canPay" value="${awaitingPayment and not verifyingPayment}"/>

        <article class="panel mb-3 px-3 px-md-4"
                 data-order-state="${order.orderId}|<c:out value='${order.orderStatus}'/>|<c:out value='${order.paymentStatus}'/>|<c:out value='${order.cancelRequestStatus}'/>|${verifyingPayment}"
                 aria-labelledby="order-${order.orderId}">

            <%-- Order information --%>

            <div class="bar py-3 border-bottom">

                <div class="d-flex flex-column flex-sm-row gap-1 gap-sm-2 align-items-sm-center">

                    <h2 class="h6 fw-bold mb-0"
                        id="order-${order.orderId}">

                        Đơn #${order.orderId}

                    </h2>

                    <small class="text-secondary">

                        <fmt:formatDate
                            value="${order.createdAt}"
                            pattern="dd/MM/yyyy · HH:mm"/>

                    </small>

                </div>

                <%-- Order and cancellation status --%>

                <div class="d-flex flex-wrap gap-2">

                    <span class="state <c:out value='${order.orderStatus}'/>">

                        <c:out value="${verifyingPayment ? 'Chờ xác minh' : statusLabels[order.orderStatus]}"
                               default="Đang cập nhật"/>

                    </span>

                    <%-- UC-8.2: Payment and fulfillment are independent. --%>
                    <span class="small text-secondary align-self-center">
                        <c:choose>
                            <c:when test="${verifyingPayment}">VNPay</c:when>
                            <c:when test="${order.totalAmount eq 0}">Không cần thanh toán</c:when>
                            <c:when test="${order.paymentStatus eq 'PAID'}">Đã thanh toán</c:when>
                            <c:when test="${order.paymentStatus eq 'PENDING'}">Đang xác minh</c:when>
                            <c:when test="${order.paymentStatus eq 'FAILED'}">Thanh toán thất bại</c:when>
                            <c:when test="${order.paymentStatus eq 'EXPIRED'}">Hết hạn thanh toán</c:when>
                            <c:when test="${order.paymentStatus eq 'CANCELLED'}">Đã hủy thanh toán</c:when>
                            <c:otherwise>Chưa thanh toán</c:otherwise>
                        </c:choose>
                    </span>

                    <c:if test="${order.cancelRequestStatus eq 'PENDING'}">

                        <span class="state review">
                            Chờ duyệt hủy
                        </span>

                    </c:if>

                </div>

            </div>

            <%-- 8. Order products --%>

            <c:set var="items"
                   value="${orderItems[order.orderId]}"/>

            <c:if test="${empty items}">

                <p class="py-3 mb-0 text-secondary">
                    Chưa có thông tin sản phẩm.
                </p>

            </c:if>

            <c:forEach var="item" items="${items}">

                <div class="product py-3 border-bottom">

                    <%-- Product image --%>

                    <div class="photo">

                        <c:choose>

                            <c:when test="${not empty item.imageUrl}">

                                <img src="${ctx}/<c:out value='${item.imageUrl}'/>"
                                     alt=""
                                     loading="lazy">

                            </c:when>

                            <c:otherwise>

                                <img src="${ctx}/assets/images/checkout-parcel.svg"
                                     alt="">

                            </c:otherwise>

                        </c:choose>

                    </div>

                    <%-- Product information --%>

                    <div class="text-break">

                        <strong>

                            <c:out value="${item.productName}"
                                   default="Sản phẩm đã đặt"/>

                        </strong>

                        <small class="d-block text-secondary mt-1">

                            <c:out value="${item.variantLabel}"/>

                        </small>

                    </div>

                    <%-- Quantity and unit price --%>

                    <dl class="item-pricing price">
                        <div>
                            <dt>Số lượng</dt>
                            <dd>${item.quantity}</dd>
                        </div>
                        <div class="unit-price">
                            <dt>Đơn giá</dt>
                            <dd><fmt:formatNumber value="${item.price}" pattern="#,##0"/> ₫</dd>
                        </div>
                    </dl>

                </div>

            </c:forEach>

            <%-- 9. Order total and actions --%>

            <div class="bar py-3">

                <div class="order-total price">

                    <span class="text-secondary me-2">
                        Tổng tiền
                    </span>

                    <strong>

                        <fmt:formatNumber
                            value="${order.totalAmount}"
                            pattern="#,##0"/> ₫

                    </strong>

                </div>

                <div class="actions d-flex gap-2">

                    <%-- UC-8.3: View My Order Detail --%>

                    <a class="btn ${canPay ? 'btn-outline-primary' : 'btn-primary'}"
                       href="${ctx}/my-orders/detail?id=${order.orderId}"
                       aria-label="Xem chi tiết đơn #${order.orderId}">
                        Xem chi tiết
                        <c:if test="${not canPay}">
                            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                                 stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                                <path d="M5 12h14m-6-6 6 6-6 6"/>
                            </svg>
                        </c:if>
                    </a>

                    <%-- UC-10: Resume pending payment --%>

                    <c:if test="${canPay}">

                        <a class="btn btn-primary"
                           href="${ctx}/payment?id=${order.orderId}">

                            Thanh toán

                        </a>

                    </c:if>

                </div>

            </div>

        </article>

    </c:forEach>

    <%-- 10. Pagination --%>

    <c:if test="${pageCount gt 1}">

        <form method="get"
              action="${ctx}/my-orders"
              aria-label="Phân trang"
              class="d-flex justify-content-center align-items-center
                     flex-wrap gap-3 mt-4">

            <input type="hidden"
                   name="status"
                   value="${activeTab}">

            <input type="hidden"
                   name="q"
                   value="<c:out value='${query}'/>">

            <button class="btn btn-outline-secondary"
                    type="submit"
                    name="page"
                    value="${currentPage - 1}"
                    ${currentPage le 1 ? 'disabled' : ''}>

                Trước

            </button>

            <span>
                Trang ${currentPage} / ${pageCount}
            </span>

            <button class="btn btn-outline-secondary"
                    type="submit"
                    name="page"
                    value="${currentPage + 1}"
                    ${currentPage ge pageCount ? 'disabled' : ''}>

                Sau

            </button>

        </form>

    </c:if>

</section>

<%@ include file="/WEB-INF/include/order-footer.jspf" %>
