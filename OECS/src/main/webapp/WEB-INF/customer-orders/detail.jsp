<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>

<%@ include file="/WEB-INF/include/header.jsp" %>

<fmt:setLocale value="vi_VN"/>

<c:set var="ctx" value="${pageContext.request.contextPath}"/>

<c:set var="status" value="${order.orderStatus}"/>

<c:set var="needsReview"
       value="${status eq 'CONFIRMED' or status eq 'PACKING'}"/>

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
</style>

<section id="order-detail" aria-labelledby="order-title">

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

    <c:if test="${not empty sessionScope.customerOrderMessage}">

        <div class="alert alert-success" role="status">
            <c:out value="${sessionScope.customerOrderMessage}"/>
        </div>

        <c:remove var="customerOrderMessage" scope="session"/>

    </c:if>

    <c:if test="${not empty sessionScope.customerOrderError}">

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

                    <c:when test="${contactStoreToCancel}">

                        <p class="small mt-3 mb-0">

                            Đơn đã thanh toán online.
                            Vui lòng liên hệ cửa hàng nếu cần hủy.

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

    <c:if test="${canRequestReturnExchange
                  or not empty returnExchangeRequests}">

          <section class="panel mt-3">

              <h2>Trả hàng và hoàn tiền</h2>
              <c:if test="${canRequestReturnExchange}">

                  <p>
                      Bạn có thể yêu cầu trả hàng trong 7 ngày
                      kể từ khi nhận hàng.
                      Mỗi SKU chỉ được gửi yêu cầu một lần. Trả một phần tối đa 5 SKU hoặc chọn toàn bộ đơn hàng.
                  </p>

                  <a class="btn btn-outline-primary"
                     href="${ctx}/return-exchange?orderId=${order.orderId}">

                      Yêu cầu trả hàng

                  </a>

              </c:if>

              <c:forEach var="r" items="${returnExchangeRequests}">

                  <div class="border-top mt-3 pt-3">

                      <div class="bar">

                          <strong>
                              <c:url var="returnDetailUrl" value="/return-exchange">
                                  <c:param name="view" value="detail"/>
                                  <c:param name="id" value="${r.requestId}"/>
                              </c:url>
                              <a href="<c:out value='${returnDetailUrl}'/>">Yêu cầu #${r.requestId}</a>
                          </strong>

                          <small>

                              Gửi lúc

                              <fmt:formatDate
                                  value="${r.createdAt}"
                                  pattern="dd/MM/yyyy HH:mm"/>

                          </small>

                      </div>

                      <p class="my-2">
                          <c:out value="${r.reason}"/>
                      </p>

                      <c:choose>

                          <c:when test="${r.requestStatus eq 'PENDING'}">

                              Đang chờ xử lý.
                              Vui lòng chờ cửa hàng hướng dẫn trả hàng.

                          </c:when>

                          <c:when test="${r.requestStatus eq 'APPROVED'}">

                              Đã chấp nhận.
                              Theo dõi kết quả từng sản phẩm bên dưới.

                          </c:when>

                          <c:when test="${r.requestStatus eq 'REJECTED'}">

                              Đã từ chối.
                              Bạn có thể gửi yêu cầu cho SKU khác chưa từng được yêu cầu trả, nếu đơn vẫn đủ điều kiện.

                          </c:when>

                          <c:otherwise>

                              Đang xác minh yêu cầu.

                          </c:otherwise>

                      </c:choose>

                      <c:if test="${not empty r.reviewedAt}">

                          <small class="d-block">

                              Xử lý lúc

                              <fmt:formatDate
                                  value="${r.reviewedAt}"
                                  pattern="dd/MM/yyyy HH:mm"/>

                          </small>

                      </c:if>

                      <c:if test="${not empty r.staffNote}">

                          <div>

                              Ghi chú của cửa hàng —
                              <c:out value="${r.staffNote}"/>

                          </div>

                      </c:if>

                      <%-- Individual return items --%>

                      <c:forEach var="line" items="${r.items}">

                          <div class="bg-light rounded-3 p-3 mt-2">

                              <strong>

                                  <c:out value="${line.productName}"/>
                                  × ${line.quantity}

                              </strong>

                              <small class="d-block mb-2">

                                  SKU · <c:out value="${line.skuCode}"/>

                              </small>

                              <c:choose>

                                  <c:when test="${line.itemStatus eq 'PENDING'}">

                                      Đang chờ duyệt

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'APPROVED'
                                                  or line.itemStatus eq 'WAITING_CUSTOMER_SHIP'}">

                                          Chờ gửi hàng về cửa hàng

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'RECEIVED_PENDING_QC'}">

                                      Đã nhận hàng, chờ kiểm tra

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'REFUND_PENDING'}">

                                      Đang xử lý hoàn tiền

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'REFUND_DONE'
                                                  and line.refundStatus eq 'SUCCESS'}">

                                          <strong class="text-success">

                                              Đã hoàn tiền

                                              <c:if test="${line.refundAmount ne null}">

                                                  <fmt:formatNumber
                                                      value="${line.refundAmount}"
                                                      pattern="#,##0"/> ₫

                                              </c:if>

                                          </strong>

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'REFUND_FAILED'}">

                                      Hoàn tiền chưa thành công.
                                      Vui lòng liên hệ cửa hàng để kiểm tra.

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'QC_FAILED'}">

                                      Không đạt điều kiện hoàn tiền

                                  </c:when>

                                  <c:when test="${line.itemStatus eq 'REJECTED'}">

                                      Đã từ chối

                                  </c:when>

                                  <c:otherwise>

                                      Đang xác minh trạng thái

                                  </c:otherwise>

                              </c:choose>

                              <c:if test="${not empty line.updatedAt}">

                                  <small class="d-block text-secondary">

                                      Cập nhật

                                      <fmt:formatDate
                                          value="${line.updatedAt}"
                                          pattern="dd/MM/yyyy HH:mm"/>

                                  </small>

                              </c:if>

                          </div>

                      </c:forEach>

                  </div>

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

                <%-- BR-45: Restore voucher usage only after successful cancellation. --%>

                <c:if test="${order.discountAmount gt 0}">

                    <p class="small text-secondary">

                        Khi đơn được hủy thành công,
                        bạn sẽ được hoàn lại lượt dùng voucher.

                    </p>

                </c:if>

                <%-- BR-13: Require a reason for confirmed and packing orders. --%>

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

        <script>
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

            if (location.hash === '#cancel-order') {
                cancelDialog.showModal();
            }
        </script>

    </c:if>

</section>

<%@ include file="/WEB-INF/include/footer.jsp" %>
