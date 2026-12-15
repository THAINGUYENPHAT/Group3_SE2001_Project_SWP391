<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<c:set var="orderLayout" value="store"/>
<c:set var="orderPage" value="detail"/>
<c:set var="orderTitle" value="Chi tiết đơn hàng #${order.orderId}"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>

<fmt:setLocale value="vi_VN"/>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<c:set var="status" value="${order.orderStatus}"/>

<style>
    #order-detail {
        max-width: 1120px;
        margin: 0 auto 48px;
        color: #14223b;
        overflow-wrap: anywhere;
    }

    #order-detail .panel {
        padding: 22px;
        background: white;
        border: 1px solid #dfe5ee;
        border-radius: 16px;
    }

    #order-detail .columns {
        display: grid;
        gap: 16px;
    }

    @media (min-width: 992px) {
        #order-detail .columns {
            grid-template-columns: minmax(0,7fr) minmax(0,5fr);
        }
    }

    #order-detail .bar {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: 10px;
        flex-wrap: wrap;
    }

    #order-detail h2 {
        font-size: 18px;
        font-weight: 700;
        margin-bottom: 16px;
    }

    #order-detail .btn {
        min-height: 44px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        font-weight: 600;
        border-radius: 9px;
    }

    #order-detail .btn-primary {
        background: #205be7;
    }

    #order-detail .btn-primary:hover {
        background: #1744b0;
    }

    #order-detail .state {
        background: #edf4ff;
        color: #164db8;
        font-size: 14px;
        padding: 6px 12px;
        border-radius: 8px;
    }

    #order-detail .CANCELLED,
    #order-detail .EXPIRED {
        background: #e9eef5;
        color: #475569;
    }

    #order-detail .COMPLETED {
        background: #e1f8ef;
        color: #056344;
    }

    #order-detail .PENDING_PAYMENT {
        background: #fff2d7;
        color: #874500;
    }

    /* Order tracking */

    #order-detail .steps {
        display: flex;
        list-style: none;
        font-size: 14px;
        text-align: center;
    }

    #order-detail .steps li {
        flex: 1;
        position: relative;
        color: #59677e;
    }

    #order-detail .steps li + li::before {
        content: "";
        height: 3px;
        background: #e2e8f0;
        position: absolute;
        top: 15px;
        right: 50%;
        width: 100%;
    }

    #order-detail .steps b {
        display: grid;
        place-items: center;
        width: 32px;
        height: 32px;
        border-radius: 50%;
        background: #e9eef5;
        margin: 0 auto 9px;
        position: relative;
        z-index: 1;
    }

    #order-detail .steps .done b,
    #order-detail .steps li.done::before {
        color: white;
        background: #205be7;
    }

    #order-detail .steps [aria-current="step"] b {
        box-shadow: 0 0 0 5px #e1ebff;
    }

    #order-detail .steps .done {
        color: #174bb4;
        font-weight: 600;
    }

    #order-detail .steps small {
        display: block;
        color: #59677e;
        font-weight: 400;
    }

    /* Order products */

    #order-detail .product {
        display: grid;
        grid-template-columns: 68px minmax(0,1fr) auto;
        gap: 14px;
        align-items: center;
    }

    #order-detail .product + .product {
        border-top: 1px solid #e5eaf1;
        margin-top: 14px;
        padding-top: 14px;
    }

    #order-detail img {
        width: 100%;
        height: 68px;
        object-fit: contain;
        border-radius: 10px;
        background: #f7f9fc;
    }

    #order-detail .price {
        font-variant-numeric: tabular-nums;
        white-space: nowrap;
    }

    /* Cancellation dialog */

    #order-detail dialog {
        width: min(440px,92%);
        color: inherit;
    }

    #order-detail dialog::backdrop {
        background: #0f172a80;
    }

    #order-detail :focus-visible {
        outline: 3px solid #205be7;
        outline-offset: 3px;
    }

    /* Mobile layout */

    @media (max-width: 767px) {

        #order-detail .panel {
            padding: 16px;
        }

        #order-detail .steps {
            display: block;
            text-align: left;
        }

        #order-detail .steps li {
            display: flex;
            align-items: center;
            gap: 10px;
        }

        #order-detail .steps li + li {
            margin-top: 14px;
        }

        #order-detail .steps li + li::before {
            width: 3px;
            height: 28px;
            top: -19px;
            left: 15px;
        }

        #order-detail .steps b {
            margin: 0;
            flex-shrink: 0;
        }

        #order-detail .steps small {
            margin-left: auto;
        }

        #order-detail .product {
            grid-template-columns: 52px minmax(0,1fr);
            gap: 6px 12px;
        }

        #order-detail img {
            grid-row: span 2;
            height: 52px;
        }
    }

    @media (max-width: 380px) {
        .app-header .brand-logo-header .flex-column {
            display: none !important;
        }
    }
    #order-detail .review-action-btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        gap: 7px;
        margin-top: 10px;
        padding: 7px 14px;
        border: 1px solid #bfdbfe;
        border-radius: 8px;
        background: #eff6ff;
        color: #205be7;
        font-size: 13px;
        font-weight: 600;
        text-decoration: none;
        transition: all 0.2s ease;
    }

    #order-detail .review-action-btn:hover {
        background: #205be7;
        border-color: #205be7;
        color: #ffffff;
    }

    #order-detail .review-action-btn i {
        font-size: 15px;
    }

    .return-request-card { border: 1px solid #dfe7f1; border-radius: 12px; padding: 18px; margin-top: 16px; }
    .return-reason { background: #f5f8fc; border-radius: 8px; padding: 12px; white-space: pre-wrap; overflow-wrap: anywhere; }
    .return-device { border-top: 1px solid #e5eaf1; padding: 12px 0; }
    .return-device:first-child { border-top: 0; }
    .return-device-code { display: block; color: #526784; font-size: 13px; overflow-wrap: anywhere; }
    .return-chip { display: inline-block; color: #24558a; background: #edf6ff; padding: 4px 9px; border-radius: 7px; font-size: 12px; font-weight: 600; }
    .return-chip-wait { background: #fff7df; color: #946200; }
    .return-chip-ok { background: #e4f8ec; color: #187744; }
    .return-chip-fail { background: #ffebeb; color: #b42318; }
    .return-money { padding: 14px; background: #f5f8fc; border: 1px solid #e2e8f0; border-radius: 10px; font-size: 14px; }
    .return-total { color: #205be7; font-size: 18px; text-align: right; }

</style>

<section id="order-detail" data-order-state="${order.orderId}|<c:out value='${status}'/>|<c:out value='${order.paymentStatus}'/>|<c:out value='${order.cancelRequestStatus}'/>|${canCancelOrder}" aria-labelledby="order-title">

    <%-- 1. UC-8.3: Order overview --%>

    <div class="bar mb-2">

        <a class="btn btn-link text-decoration-none px-0"
           data-order-back href="${ctx}/my-orders">

            ← Đơn hàng của tôi

        </a>

        <a class="btn btn-link text-decoration-none px-0"
           href="${ctx}/my-orders/detail?id=${order.orderId}">

            Tải lại

        </a>

    </div>

    <div class="bar mb-4">

        <div class="d-flex align-items-center flex-wrap gap-3">

            <h1 class="h3 fw-bold mb-0" id="order-title">
                Đơn hàng #${order.orderId}
            </h1>

            <strong class="state <c:out value='${status}'/>">

                <c:out value="${statusLabels[status]}"
                       default="Đang cập nhật"/>

            </strong>

        </div>

        <small class="text-secondary">

            Đặt ngày

            <fmt:formatDate value="${order.createdAt}"
                            pattern="dd/MM/yyyy · HH:mm"/>

        </small>

    </div>

    <%-- 2. Session messages --%>

    <c:if test="${not empty orderingRestriction}">

        <div class="alert alert-warning" role="alert">
            <c:out value="${orderingRestriction}"/>
        </div>

    </c:if>

    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.customerOrderMessage}">

        <div class="alert alert-success" role="status">
            <c:out value="${sessionScope.customerOrderMessage}"/>
        </div>

        <c:remove var="customerOrderMessage" scope="session"/>

    </c:if>

    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.customerOrderError}">

        <div class="alert alert-danger" role="alert">
            <c:out value="${sessionScope.customerOrderError}"/>
        </div>

        <c:remove var="customerOrderError" scope="session"/>

    </c:if>

    <c:if test="${not empty returnSuccessMessage}">

        <div class="alert alert-success" role="status">
            <c:out value="${returnSuccessMessage}"/>
        </div>

    </c:if>

    <%-- 3. OrderService.trackingSteps builds the delivery timeline. --%>

    <c:if test="${not empty trackingSteps}">

        <ol class="panel steps mb-3"
            aria-label="Tiến trình đơn hàng">

            <c:forEach var="step"
                       items="${trackingSteps}"
                       varStatus="loop">

                <li class="${step.done ? 'done' : ''}"
                    aria-current="${step.current ? 'step' : 'false'}">

                    <b aria-hidden="true">

                        ${step.done and not step.current
                          ? '✓' : loop.count}

                    </b>

                    <span>
                        <c:out value="${step.label}"/>
                    </span>

                    <c:if test="${not empty step.at}">

                        <small>

                            <fmt:formatDate value="${step.at}"
                                            pattern="dd/MM · HH:mm"/>

                        </small>

                    </c:if>

                </li>

            </c:forEach>

        </ol>

    </c:if>

    <div class="columns">

        <div>

            <%-- 4. Products and reviews --%>

            <section class="panel mb-3">

                <h2>Sản phẩm đã đặt</h2>

                <c:if test="${empty items}">

                    Chưa có thông tin sản phẩm.

                </c:if>

                <c:forEach var="item" items="${items}">

                    <div class="product">

                        <c:set var="photo"
                               value="${empty item.imageUrl
                                        ? 'assets/images/checkout-parcel.svg'
                                        : item.imageUrl}"/>

                        <img src="${ctx}/<c:out value='${photo}'/>"
                             alt=""
                             loading="lazy">

                        <div>

                            <strong>

                                <c:out value="${item.productName}"
                                       default="Sản phẩm đã đặt"/>

                            </strong>

                            <small class="d-block text-secondary mt-1">
                                <c:out value="${item.variantLabel}"/>
                            </small>

                            <c:if test="${(status eq 'COMPLETED' or status eq 'DELIVERED') and item.quantity eq 1 and not empty item.skuCode and item.skuCode ne 'Chưa gán' and item.skuCode ne 'Không gán'}">
                                <span class="return-device-code mt-1">Mã định danh: <c:out value="${item.skuCode}"/></span>
                            </c:if>
                            <c:set var="deviceReturn" value="${returnByOrderItemId[item.orderItemId]}"/>
                            <c:if test="${not empty deviceReturn}">
                                <div class="mt-2"><span class="return-chip ${deviceReturn.refundStatus eq 'SUCCESS' ? 'return-chip-ok' : (deviceReturn.refundStatus eq 'FAILED' or deviceReturn.itemStatus eq 'QC_FAILED' or deviceReturn.itemStatus eq 'REJECTED' ? 'return-chip-fail' : 'return-chip-wait')}"><c:out value="${deviceReturn.displayStatus}" default="Đang xác minh"/></span></div>
                            </c:if>
                            <small>

                                Số lượng ${item.quantity}

                                <c:if test="${item.quantity gt 1}">

                                    × <fmt:formatNumber
                                        value="${item.price}"
                                        pattern="#,##0"/> ₫

                                </c:if>

                            </small>

                        </div>

                        <div class="text-md-end">

                            <strong class="price">

                                <fmt:formatNumber
                                    value="${item.price * item.quantity}"
                                    pattern="#,##0"/> ₫

                            </strong>

                            <%-- Product review --%>

                            <c:if test="${(status eq 'COMPLETED'
                                          or status eq 'DELIVERED')
                                          and not empty item.orderItemId}">

                                  <div>

                                      <a class="review-action-btn"
                                         href="${ctx}/review?view=create&amp;orderItemId=${item.orderItemId}">

                                          <i class="bi bi-star"></i>
                                          Đánh giá

                                      </a>

                                  </div>

                            </c:if>

                        </div>

                    </div>

                </c:forEach>

            </section>

            <%-- 5. Shipping information --%>

            <section class="panel">

                <h2>Thông tin nhận hàng</h2>

                <strong>
                    <c:out value="${order.recipientName}"/>
                </strong>

                · <c:out value="${order.recipientPhone}"/>

                <p class="text-secondary mt-1 mb-0">

                    <c:out value="${order.shippingAddress}"/>

                </p>

            </section>

        </div>

        <%-- 6. UC-10: Payment summary and actions --%>

        <div>

            <aside class="panel">

                <h2>Thanh toán</h2>

                <c:set var="subtotal"
                       value="${order.totalAmount
                                + order.discountAmount
                                - order.shippingFee}"/>

                <div class="bar mb-2">

                    <span>Tiền hàng</span>

                    <span class="price">

                        <fmt:formatNumber
                            value="${subtotal}"
                            pattern="#,##0"/> ₫

                    </span>

                </div>

                <div class="bar mb-2">

                    <span>Phí vận chuyển</span>

                    <span class="price">

                        <fmt:formatNumber
                            value="${order.shippingFee}"
                            pattern="#,##0"/> ₫

                    </span>

                </div>

                <c:if test="${order.discountAmount gt 0}">

                    <div class="bar text-success">

                        <span>Giảm giá</span>

                        <span class="price">

                            −<fmt:formatNumber
                                value="${order.discountAmount}"
                                pattern="#,##0"/> ₫

                        </span>

                    </div>

                </c:if>

                <div class="bar border-top mt-3 pt-3">

                    <strong>Tổng tiền</strong>

                    <strong class="price fs-4">

                        <fmt:formatNumber
                            value="${order.totalAmount}"
                            pattern="#,##0"/> ₫

                    </strong>

                </div>

                <%-- Payment method and status --%>

                <div class="bar small text-secondary mt-3">

                    <c:out value="${order.paymentMethod eq 'COD'
                                    ? 'Thanh toán khi nhận hàng'
                                    : order.paymentMethod}"/>

                    <strong>

                        <c:choose>

                            <c:when test="${order.paymentStatus eq 'PAID'
                                            and order.totalAmount eq 0}">

                                    Không cần thanh toán

                            </c:when>

                            <c:when test="${order.paymentStatus eq 'PAID'}">
                                Đã thanh toán
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'REFUNDED'}">
                                Đã hoàn tiền
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'UNPAID'}">
                                Chưa thanh toán
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'PENDING'}">
                                Chờ thanh toán
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'FAILED'}">
                                Thanh toán thất bại
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'CANCELLED'}">
                                Đã hủy giao dịch
                            </c:when>

                            <c:when test="${order.paymentStatus eq 'EXPIRED'}">
                                Đã hết hạn
                            </c:when>

                            <c:otherwise>
                                Đang cập nhật
                            </c:otherwise>

                        </c:choose>

                    </strong>

                </div>

                <%-- Resume pending payment --%>

                <c:if test="${status eq 'PENDING_PAYMENT'}">

                    <a class="btn btn-primary w-100 mt-3"
                       href="${ctx}/payment?id=${order.orderId}">

                        Tiếp tục thanh toán

                    </a>

                </c:if>

                <%-- 7. BR-13, BR-71: Cancellation options --%>

                <c:choose>

                    <c:when test="${order.cancelRequestStatus eq 'PENDING'}">

                        <p class="alert alert-warning mt-3 mb-0"
                           role="status">

                            Yêu cầu hủy đang chờ nhân viên duyệt.

                        </p>

                    </c:when>

                    <c:when test="${canCancelOrder}">

                        <button type="button"
                                class="btn btn-outline-danger w-100 mt-3"
                                id="cancel-order">

                            ${needsReview
                              ? 'Yêu cầu hủy đơn'
                              : 'Hủy đơn hàng'}

                        </button>

                    </c:when>

                </c:choose>

            </aside>

        </div>

    </div>

    <%-- 8. Status history, newest first --%>

    <section class="panel mt-3">

        <h2>Lịch sử đơn hàng</h2>

        <c:if test="${empty history}">
            Chưa có lịch sử trạng thái.
        </c:if>

        <c:forEach var="entry" items="${history}">

            <c:set var="approved"
                   value="${entry.status eq 'CANCELLED'
                            and entry.actorType eq 'STAFF'
                            and order.cancelRequestStatus eq 'APPROVED'}"/>

            <div class="border-top py-2">

                <div class="bar">

                    <strong>

                        <c:out value="${approved
                                        ? 'Nhân viên đã duyệt hủy đơn'
                                        : entry.label}"/>

                    </strong>

                    <small class="text-secondary">

                        <fmt:formatDate
                            value="${entry.updatedAt}"
                            pattern="dd/MM/yyyy · HH:mm:ss"/>

                    </small>

                </div>

                <c:set var="historyReason"
                       value="${approved
                                and not empty order.cancelReviewNote
                                ? order.cancelReviewNote
                                : entry.reason}"/>

                <c:if test="${not empty historyReason}">

                    <c:choose>

                        <c:when test="${entry.status eq 'CANCELLED'}">

                            <div class="mt-2 px-3 py-2 rounded-3"
                                 style="background: #fef2f2;
                                 color: #b91c1c;
                                 font-size: 14px;">

                                <strong>Lý do hủy đơn:</strong>
                                <c:out value="${historyReason}"/>

                            </div>

                        </c:when>

                        <c:otherwise>

                            <small class="text-secondary">
                                <strong>Ghi chú:</strong>
                                <c:out value="${historyReason}"/>
                            </small>

                        </c:otherwise>

                    </c:choose>

                </c:if>

            </div>

        </c:forEach>

    </section>

    <%-- 9. ReturnExchangeServlet: Create and track return requests --%>
    <c:if test="${canRequestReturnExchange or not empty returnExchangeRequests}">
        <section class="panel mt-3">
            <div class="bar mb-2">
                <h2 class="mb-0">Trả hàng và hoàn tiền</h2>
                <c:if test="${canRequestReturnExchange}">
                    <a class="btn btn-outline-primary" href="${ctx}/return-exchange?orderId=${order.orderId}"><i class="bi bi-arrow-counterclockwise me-2"></i>${empty returnExchangeRequests ? 'Yêu cầu trả hàng' : 'Yêu cầu trả thêm sản phẩm'}</a>
                </c:if>
            </div>
            <c:choose>
                <c:when test="${canRequestReturnExchange}"><p class="small text-muted mb-2">Yêu cầu trong vòng 7 ngày kể từ khi nhận hàng. Mỗi thiết bị chỉ được yêu cầu trả một lần; tối đa 5 sản phẩm mỗi lần trả một phần hoặc trả toàn bộ đơn trong một yêu cầu.</p></c:when>
                <c:otherwise><p class="small text-muted mb-2">Hiện không có thêm sản phẩm đủ điều kiện gửi yêu cầu trả hàng.</p></c:otherwise>
            </c:choose>
            <c:forEach var="r" items="${returnExchangeRequests}">
                <article class="return-request-card">
                    <c:url var="returnDetailUrl" value="/return-exchange"><c:param name="view" value="detail"/><c:param name="id" value="${r.requestId}"/></c:url>
                    <div class="bar">
                        <a class="fw-bold text-decoration-none" href="<c:out value='${returnDetailUrl}'/>">Yêu cầu trả hàng #${r.requestId}</a>
                        <span class="return-chip ${r.requestStatus eq 'APPROVED' ? 'return-chip-ok' : (r.requestStatus eq 'REJECTED' ? 'return-chip-fail' : 'return-chip-wait')}"><c:choose><c:when test="${r.requestStatus eq 'APPROVED'}">Đã chấp nhận</c:when><c:when test="${r.requestStatus eq 'REJECTED'}">Đã từ chối</c:when><c:when test="${r.requestStatus eq 'PENDING'}">Chờ duyệt</c:when><c:otherwise>Đang xác minh</c:otherwise></c:choose></span>
                    </div>
                    <div class="small text-muted mt-1 mb-3">Gửi lúc <fmt:formatDate value="${r.createdAt}" pattern="dd/MM/yyyy · HH:mm"/></div>
                    <div class="return-reason"><strong>Lý do trả hàng:</strong> <c:out value="${r.reason}"/></div>
                    <c:if test="${not empty r.staffNote}"><div class="return-reason mt-2"><strong>Ghi chú của cửa hàng:</strong> <c:out value="${r.staffNote}"/></div></c:if>
                    <c:if test="${not empty r.reviewedAt}"><div class="small text-muted mt-2">Xử lý lúc <fmt:formatDate value="${r.reviewedAt}" pattern="dd/MM/yyyy HH:mm"/></div></c:if>
                    <div class="mt-3">
                        <c:forEach var="line" items="${r.items}">
                            <article class="return-device">
    <div class="d-flex flex-wrap justify-content-between align-items-start gap-2">
        <div>
            <strong><c:out value="${line.productName}"/> × <c:out value="${line.quantity}"/></strong>
            <c:if test="${not empty line.skuCode}"><span class="return-device-code">Mã định danh: <c:out value="${line.skuCode}"/></span></c:if>
        </div>
        <div class="text-end">
            <c:if test="${line.purchaseGross ne null}"><div class="fw-bold mb-1"><fmt:formatNumber value="${line.purchaseGross}" pattern="#,##0"/> ₫</div></c:if>
            <span class="return-chip ${line.refundStatus eq 'SUCCESS' ? 'return-chip-ok' : (line.refundStatus eq 'FAILED' or line.itemStatus eq 'QC_FAILED' or line.itemStatus eq 'REJECTED' ? 'return-chip-fail' : 'return-chip-wait')}"><c:out value="${line.displayStatus}" default="Đang xác minh"/></span>
        </div>
    </div>
    <c:if test="${not empty line.updatedAt}"><div class="small text-muted mt-1">Cập nhật: <fmt:formatDate value="${line.updatedAt}" pattern="dd/MM/yyyy HH:mm"/></div></c:if>
    <c:if test="${line.allocatedRefundAmount ne null}"><div class="small mt-2 ${line.refundStatus eq 'SUCCESS' ? 'text-success' : 'text-secondary'}"><strong>${line.refundStatus eq 'SUCCESS' ? 'Đã hoàn:' : 'Khoản hoàn đã ghi nhận:'}</strong> <fmt:formatNumber value="${line.allocatedRefundAmount}" pattern="#,##0"/> ₫</div></c:if>
</article>
                        </c:forEach>
                    </div>
                    <div class="return-money mt-3">
    <c:if test="${r.purchaseGross ne null}">
        <div class="d-flex justify-content-between gap-2 mb-2"><span>Giá trị hàng yêu cầu trả</span><strong><fmt:formatNumber value="${r.purchaseGross}" pattern="#,##0"/> ₫</strong></div>
    </c:if>
    <c:if test="${r.hasPendingEstimate}">
        <div class="d-flex justify-content-between align-items-center gap-2 mb-2"><strong>Tổng tiền hoàn dự kiến</strong><strong class="return-total"><c:choose><c:when test="${r.estimatedRefundTotal ne null}"><fmt:formatNumber value="${r.estimatedRefundTotal}" pattern="#,##0"/> ₫</c:when><c:otherwise>Đang xác minh</c:otherwise></c:choose></strong></div>
        <div class="small text-muted mb-2">Bao gồm khoản đã ghi nhận (nếu có), sau khi phân bổ giảm giá và phí giao hàng đủ điều kiện hoàn. Số tiền có thể thay đổi theo kết quả kiểm tra và các yêu cầu trả khác.</div>
    </c:if>
    <div class="d-flex justify-content-between gap-2 mb-2"><span>Đã ghi nhận hoàn, chưa hoàn thành</span><strong><fmt:formatNumber value="${r.unpaidAllocatedTotal}" pattern="#,##0"/> ₫</strong></div>
    <div class="d-flex justify-content-between gap-2"><span>Đã hoàn thành công</span><strong class="text-success"><fmt:formatNumber value="${r.paidRefundTotal}" pattern="#,##0"/> ₫</strong></div>
    <div class="small text-muted mt-2">Phí gửi hàng trả về được xử lý riêng theo nguyên nhân trả hàng.</div>
</div>
                    <c:if test="${r.requestStatus eq 'PENDING'}"><p class="small text-muted mt-3 mb-0">Cửa hàng đang xem xét yêu cầu trả hàng của bạn.</p></c:if>
                    <a class="btn btn-outline-primary w-100 mt-3" href="<c:out value='${returnDetailUrl}'/>">Xem chi tiết yêu cầu <i class="bi bi-chevron-right ms-2"></i></a>
                </article>
            </c:forEach>
        </section>
    </c:if>

    <%-- 10. UC-8.4: Confirm cancellation or request staff approval --%>

    <c:if test="${canCancelOrder}">

        <dialog class="panel"
                id="cancelModal"
                aria-labelledby="cancelTitle">

            <form method="post"
                  action="${ctx}/my-orders/cancel">

                <input type="hidden"
                       name="id"
                       value="${order.orderId}">

                <input type="hidden"
                       name="csrfToken"
                       value="<c:out value='${sessionScope.customerOrderToken}'/>">

                <h2 id="cancelTitle">

                    ${needsReview ? 'Yêu cầu hủy' : 'Hủy'}
                    đơn #${order.orderId}?

                </h2>

                <p>

                    ${needsReview
                      ? 'Đơn chỉ được hủy khi nhân viên chấp nhận yêu cầu.'
                      : 'Sau khi xác nhận, bạn không thể khôi phục đơn này.'}

                </p>

                <c:if test="${paidOnline}">
                    <p class="small text-secondary">
                        Nếu nhân viên chấp nhận hủy, cửa hàng sẽ tạo hồ sơ hoàn tiền
                        và liên hệ bạn để xử lý. Gửi yêu cầu không tự động hoàn tiền.
                    </p>
                </c:if>

                <%-- BR-45: Restore voucher usage only after successful cancellation. --%>

                <c:if test="${order.discountAmount gt 0}">

                    <p class="small text-secondary">

                        Khi đơn được hủy thành công,
                        bạn sẽ được hoàn lại lượt dùng voucher.

                    </p>

                </c:if>

                <%-- BR-13: Require a reason whenever staff review is needed. --%>

                <c:if test="${needsReview}">

                    <label for="cancelReason" class="form-label">
                        Lý do hủy đơn
                    </label>

                    <textarea id="cancelReason"
                              name="reason"
                              class="form-control mb-3"
                              rows="3"
                              maxlength="500"
                              required></textarea>

                </c:if>

                <div class="bar">

                    <button type="button"
                            class="btn btn-outline-secondary"
                            id="keepOrder">

                        Quay lại

                    </button>

                    <button type="submit"
                            class="btn btn-danger">

                        ${needsReview
                          ? 'Gửi yêu cầu hủy'
                          : 'Xác nhận hủy'}

                    </button>

                </div>

            </form>

        </dialog>

<<<<<<< HEAD
        <script>
            (() => {
            const cancelDialog =
                    document.getElementById('cancelModal');

            const cancelButton =
                    document.getElementById('cancel-order');

            cancelButton.onclick = () => cancelDialog.showModal();

            document.getElementById('keepOrder').onclick =
                    () => cancelDialog.close();

            cancelDialog.onclose = () => cancelButton.focus();

            cancelDialog.querySelector('form').onsubmit = event => {

                event.currentTarget
                        .querySelector('[type="submit"]')
                        .disabled = true;
            };

            document.addEventListener('turbo:before-render', () => {
                cancelDialog.onclose = null;
                if (cancelDialog.open) cancelDialog.close();
            }, {once: true});

            if (location.hash === '#cancel-order') {
                cancelDialog.showModal();
            }
            })();
        </script>

=======
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
    </c:if>

</section>

<%@ include file="/WEB-INF/include/order-footer.jspf" %>
