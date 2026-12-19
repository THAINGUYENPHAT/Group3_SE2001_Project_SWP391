<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="staff-detail"/>
<c:set var="orderTitle" value="Chi tiết đơn hàng #${order.orderId}"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<div class="management-screen">
<fmt:setLocale value="vi_VN"/>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="paymentLabels" value="${{'PAID':'Đã thanh toán','UNPAID':'Chưa thanh toán','PENDING':'Chờ thanh toán',
    'FAILED':'Thất bại','CANCELLED':'Đã hủy','EXPIRED':'Hết hạn','REFUNDED':'Đã hoàn tiền'}}"/>
<link rel="stylesheet" href="${ctx}/assets/css/admin-orders.css">

<%-- UC-16.2: Order detail and payment reconciliation. --%>
<section class="staff-orders" id="orderDetail" data-order-state="${order.orderId}|<c:out value='${status}'/>|<c:out value='${order.paymentStatus}'/>|<c:out value='${order.cancelRequestStatus}'/>">
    <div class="so-heading management-page-heading">
        <h1>Đơn hàng #${order.orderId}</h1>
        <span class="so-status" data-state="<c:out value='${status}'/>"><c:out value="${statusLabels[status]}" default="${order.orderStatus}"/></span>
        <span class="so-muted so-created">Ngày đặt <fmt:formatDate value="${order.createdAt}" pattern="dd/MM/yyyy · HH:mm"/></span>
    </div>
    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.successMessage}">
        <p class="alert alert-success" role="status"><c:out value="${sessionScope.successMessage}"/></p>
        <c:remove var="successMessage" scope="session"/>
    </c:if>
    <c:if test="${empty header['X-OECS-Refresh'] and not empty sessionScope.errorMessage}">
        <p class="alert alert-danger" role="alert"><c:out value="${sessionScope.errorMessage}"/></p>
        <c:remove var="errorMessage" scope="session"/>
    </c:if>
    <c:if test="${needsManualRefund}">
        <div class="alert alert-warning" role="alert">
            <strong>Cần đối soát thanh toán</strong>
            <p>Đơn đã đóng. Kiểm tra giao dịch và tình trạng hoàn tiền trước khi xử lý.</p>
            <c:if test="${empty successfulPayments}">Đơn ghi nhận đã thanh toán nhưng chưa tìm thấy giao dịch thành công.</c:if>
            <c:forEach var="payment" items="${successfulPayments}">
                <div>#${payment.transactionId} · <c:out value="${payment.method}"/> ·
                    <strong><fmt:formatNumber value="${payment.amount}"/> ₫</strong> · Mã giao dịch <c:out value="${payment.reference}"/>
                    <c:if test="${not empty payment.providerReference}"> · Mã tại cổng <c:out value="${payment.providerReference}"/></c:if>
                </div>
            </c:forEach>
        </div>
    </c:if>
    <div class="so-grid">
        <div class="so-stack">
            <section class="so-panel so-products">
                <h2><i class="bi bi-box-seam" aria-hidden="true"></i>Sản phẩm trong đơn</h2>
                <div class="table-responsive">
                <table class="so-table so-items">
                    <thead><tr><th>Sản phẩm</th><th class="text-end">Đơn giá</th><th class="text-center">SL</th><th class="text-center so-stock-heading">Tồn kho</th><th class="text-end">Thành tiền</th></tr></thead>
                    <tbody>
                        <c:set var="subtotal" value="${0}"/>
                        <c:forEach var="item" items="${items}">
                            <tr data-order-stock="${item.variantId}|${item.stockQuantity}">
                                <td><strong><c:out value="${item.productName}"/></strong><c:if test="${status ne 'PENDING_PAYMENT' and status ne 'PENDING_CONFIRMATION' and item.skuCode ne 'Không gán'}"><small class="so-item-sku">SKU: <c:out value="${item.skuCode}"/></small></c:if></td>
                                <td class="text-end"><fmt:formatNumber value="${item.price}"/> ₫</td>
                                <td class="text-center">${item.quantity}</td>
                                <td class="text-center so-stock"><strong class="${item.stockQuantity le 0 ? 'text-danger' : 'text-dark'}">${item.stockQuantity}</strong><c:if test="${item.stockQuantity le 0}"><small class="text-danger">Hết hàng</small></c:if></td>
                                <td class="text-end"><strong><fmt:formatNumber value="${item.subtotal}"/> ₫</strong></td>
                            </tr>
                            <c:set var="subtotal" value="${subtotal + item.subtotal}"/>
                        </c:forEach>
                        <c:if test="${empty items}"><tr><td colspan="5">Đơn chưa có sản phẩm.</td></tr></c:if>
                    </tbody>
                </table>
                </div>
                <p class="so-stock-help">Tồn hiện tại của từng biến thể; trừ kho khi xác nhận đơn hàng.</p>
                <div class="so-totals">
                    <div>Tiền sản phẩm <span><fmt:formatNumber value="${subtotal}"/> ₫</span></div>
                    <div>Phí giao hàng <span><fmt:formatNumber value="${order.shippingFee}"/> ₫</span></div>
                    <c:if test="${order.discountAmount gt 0}"><div>Giảm giá <span>−<fmt:formatNumber value="${order.discountAmount}"/> ₫</span></div></c:if>
                    <div>Tổng thanh toán <strong><fmt:formatNumber value="${order.totalAmount}"/> ₫</strong></div>
                </div>
            </section>

            <%-- UC-16.3 / UC-16.4: Confirm with distinct physical SKUs or advance one step. --%>
<c:if test="${pendingStockInspection}">
    <section class="so-card mb-3">
        <h2>Kiểm tra hàng đã đóng gói</h2>
        <p>Đơn đã hủy. Chỉ nhập lại kho sau khi kiểm tra hàng thực tế.</p>
        <form method="post" action="${ctx}/admin/orders">
            <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
            <input type="hidden" name="orderId" value="${order.orderId}">
            <input type="hidden" name="action" value="receiveCancelled">
            <c:forEach var="line" items="${deliveryLines}">
                <label class="form-label"><c:out value="${line.name}"/> · Tổng ${line.quantity} · Số lượng tốt</label>
                <div class="small text-muted"><c:forEach var="sku" items="${line.skuCodes}"><c:out value="${sku}"/> </c:forEach></div>
                <input class="form-control mb-2" type="number" name="goodQuantity_${line.variantId}" min="0" max="${line.quantity}" required>
            </c:forEach>
            <label class="form-check mb-2"><input class="form-check-input" type="checkbox" name="skuVerified" value="yes" required> Đã kiểm tra hàng và đối chiếu SKU</label>
            <label class="form-label">Ghi chú kiểm tra</label>
            <input class="form-control mb-2" name="reason" maxlength="400" required>
            <button class="btn btn-primary" type="submit">Ghi nhận nhập kho</button>
        </form>
    </section>
</c:if>
<c:set var="failureLabels" value="${ {'CUSTOMER_REFUSED':'Khách từ chối nhận','UNREACHABLE':'Không liên lạc được','SHOP_ERROR':'Lỗi cửa hàng','OTHER':'Lý do khác'} }"/>
<c:set var="deliveryLabels" value="${{'IN_TRANSIT':'Đang giao','FAILED':'Giao thất bại','DELIVERED':'Đã giao','RECEIVED_BACK':'Đã nhận về shop'}}"/>
<c:if test="${status eq 'SHIPPING' or not empty deliveryHistory}">
    <section class="so-card mb-3">
        <h2>Quản lý giao hàng</h2>
        <c:if test="${not empty delivery.status}">
            <p>Nhân viên <strong><c:out value="${delivery.courier}"/></strong> · Bàn giao
                <fmt:formatDate value="${delivery.startedAt}" pattern="dd/MM/yyyy HH:mm"/></p>
        </c:if>
        <c:if test="${delivery.status eq 'FAILED'}"><p class="text-danger">Giao thất bại · <c:out value="${delivery.reason}"/></p></c:if>
        <c:if test="${not empty deliveryHistory}">
            <details class="mb-3"><summary>Lịch sử các lượt giao</summary>
                <c:forEach var="attempt" items="${deliveryHistory}">
                    <p class="small mb-1"><c:out value="${attempt.courier}"/> ·
                        <fmt:formatDate value="${attempt.startedAt}" pattern="dd/MM/yyyy HH:mm"/> ·
                        <c:out value="${deliveryLabels[attempt.status]}" default="${attempt.status}"/>
                        <c:if test="${not empty attempt.failureCategory}"> · <c:out value="${failureLabels[attempt.failureCategory]}"/></c:if>
                        <c:if test="${not empty attempt.reason}"> · <c:out value="${attempt.reason}"/></c:if>
                    </p>
                </c:forEach>
            </details>
        </c:if>
        <c:choose>
            <c:when test="${empty delivery.status or delivery.status eq 'FAILED'}">
                <form method="post" action="${ctx}/admin/orders" class="mb-3">
                    <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                    <input type="hidden" name="orderId" value="${order.orderId}">
                    <input type="hidden" name="action" value="${empty delivery.status ? 'registerDelivery' : 'retryDelivery'}">
                    <label class="form-label">Nhân viên giao hàng</label>
<select class="form-select mb-2" name="courierId" required>
    <option value="">Chọn nhân viên</option>
    <c:forEach var="courier" items="${couriers}"><option value="${courier.id}"><c:out value="${courier.name}"/></option></c:forEach>
</select>
<c:if test="${empty couriers}"><p class="text-warning">Chưa có nhân viên giao hàng đang hoạt động. Vui lòng liên hệ Admin để thêm nhân viên.</p></c:if>
                    <button class="btn btn-primary" type="submit">${empty delivery.status ? 'Ghi nhận bàn giao' : 'Giao lại'}</button>
                </form>
                <c:if test="${delivery.status eq 'FAILED'}">
                    <form method="post" action="${ctx}/admin/orders">
                        <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                        <input type="hidden" name="orderId" value="${order.orderId}">
                        <input type="hidden" name="action" value="receiveFailedDelivery">
                        <p>Chỉ xác nhận sau khi hàng đã về shop. Kiểm tra số lượng còn bán được của từng biến thể.</p>
                        <c:forEach var="line" items="${deliveryLines}">
                            <label class="form-label"><c:out value="${line.name}"/> · Biến thể #${line.variantId} · Tổng ${line.quantity} · Số lượng tốt</label>
                            <div class="small text-muted mb-1">SKU:
                                <c:forEach var="sku" items="${line.skuCodes}"><c:out value="${sku}"/> </c:forEach>
                            </div>
                            <input class="form-control mb-2" type="number" name="goodQuantity_${line.variantId}" min="0" max="${line.quantity}" required>
                        </c:forEach>
                        <label class="form-check mb-2"><input class="form-check-input" type="checkbox" name="skuVerified" value="yes" required> Đã nhận đủ hàng và đối chiếu đúng SKU</label>
                        <label class="form-label">Ghi chú nhận hàng</label>
                        <input class="form-control mb-2" name="reason" maxlength="400" required>
                        <c:if test="${delivery.failureCategory eq 'CUSTOMER_REFUSED'}">
                            <label class="form-check mb-2"><input class="form-check-input" type="checkbox" name="customerResponsible" value="yes"> Đã xác minh khách chủ động từ chối và chịu trách nhiệm hủy</label>
                        </c:if>
                        <button class="btn btn-outline-danger" type="submit">Nhận hàng về shop và kết thúc đơn</button>
                    </form>
                </c:if>
            </c:when>
            <c:when test="${delivery.status eq 'IN_TRANSIT'}">
                <form method="post" action="${ctx}/admin/orders">
                    <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                    <input type="hidden" name="orderId" value="${order.orderId}">
                    <input type="hidden" name="action" value="failDelivery">
                    <label class="form-label">Nguyên nhân giao thất bại</label>
                    <select name="failureCategory" class="form-select mb-2" required>
                        <option value="">Chọn nguyên nhân</option>
                        <option value="CUSTOMER_REFUSED">Khách từ chối nhận</option>
                        <option value="UNREACHABLE">Không liên lạc được</option>
                        <option value="SHOP_ERROR">Lỗi từ cửa hàng</option>
                        <option value="OTHER">Lý do khác</option>
                    </select>
                    <label class="form-label">Chi tiết (không bắt buộc)</label>
                    <input class="form-control mb-2" name="reason" maxlength="500" placeholder="Nhập thêm nếu cần">
                    <button class="btn btn-outline-danger" type="submit">Ghi nhận giao thất bại</button>
                </form>
            </c:when>
        </c:choose>
    </section>
</c:if>
            <c:if test="${sessionScope.loggedInUser.adminOrStaff and (canAdvanceOrder or canStaffCancel or pendingCancel or not empty skuProblem or not orderWorkflowEnabled)}">
                <section class="so-panel so-actions">
                    <h2><i class="bi bi-clipboard-check" aria-hidden="true"></i>Xử lý đơn hàng</h2>
                    <c:if test="${canAdvanceOrder and status eq 'PENDING_CONFIRMATION'}"><p class="so-action-description">Chọn một mã SKU vật lý cho mỗi sản phẩm để xác nhận đơn.</p></c:if>
                    <c:if test="${not orderWorkflowEnabled}"><p>Chức năng xử lý đơn đang tạm dừng.</p></c:if>
                    <c:if test="${not empty skuProblem}"><p class="alert alert-warning" role="alert"><c:out value="${skuProblem}"/></p></c:if>
                    <c:if test="${pendingCancel}">
                        <div class="alert alert-warning">
                            <strong>Khách hàng yêu cầu hủy đơn</strong>
                            <div><c:out value="${order.cancelRequestReason}"/></div>
                        </div>
                        <button type="button" class="btn btn-danger" data-action="approveCancel">Duyệt hủy</button>
                        <button type="button" class="btn btn-outline-secondary" data-action="rejectCancel">Từ chối yêu cầu</button>
                    </c:if>
                    <c:if test="${canAdvanceOrder}">
                        <form id="orderAdvanceForm" method="post" action="${ctx}/admin/orders">
                            <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                            <input type="hidden" name="orderId" value="${order.orderId}">
                            <input type="hidden" name="expectedStatus" value="<c:out value='${status}'/>">
                            <input type="hidden" name="action" value="${status eq 'PENDING_CONFIRMATION' ? 'confirm' : 'nextStep'}">
                            <c:if test="${status eq 'PENDING_CONFIRMATION'}">
                                <c:set var="skuBlocked" value="${empty skuGroups}"/>
                                <c:if test="${empty skuGroups}"><p class="so-alert">Chưa tìm thấy sản phẩm để gán SKU.</p></c:if>
                                <c:forEach var="group" items="${skuGroups}">
                                    <div class="so-skus" role="group" aria-labelledby="sku-group-${group.variantId}" data-order-stock="${group.variantId}|${group.stock}|${group.availableCount}|${group.ready}">
                                        <div class="so-sku-heading"><div><h3 id="sku-group-${group.variantId}"><c:out value="${group.name}"/></h3><span class="so-sku-variant" style="overflow-wrap:anywhere;"><c:out value="${group.variantLabel}"/></span></div><span class="so-sku-needed">Cần ${group.quantity} mã SKU</span></div>
                                        <p class="so-sku-availability"><span>Tồn kho: <strong>${group.stock}</strong></span><span class="${group.availableCount lt group.quantity ? 'text-danger' : ''}">SKU chưa gán: <strong>${group.availableCount}</strong></span></p>
                                        <c:choose>
                                            <c:when test="${group.ready}">
                                                <div class="so-choices">
                                                    <c:forEach begin="1" end="${group.quantity}" var="unit">
                                                        <label>Mã SKU cho sản phẩm ${unit}
                                                            <select name="physicalSku" class="form-select" required>
                                                                <option value="">Chọn mã SKU</option>
                                                                <c:forEach items="${group.choices}" var="choice">
                                                                    <option value="${group.variantId}:${choice.key}"><c:out value="${choice.value}"/></option>
                                                                </c:forEach>
                                                            </select>
                                                        </label>
                                                    </c:forEach>
                                                </div>
                                            </c:when>
                                            <c:otherwise>
                                                <c:set var="skuBlocked" value="${true}"/>
                                                <div class="so-alert"><c:out value="${group.blockReason}"/></div>
                                                <c:if test="${group.stockShort}">
                                                    <button type="submit" form="stockRequest-${group.variantId}"
                                                            class="btn btn-outline-primary mt-2">
                                                        Báo Admin nhập kho
                                                    </button>
                                                </c:if>
                                                <c:url var="manageSkus" value="/product-sku">
                                                    <c:param name="productId" value="${group.productId}"/>
                                                    <c:param name="variantId" value="${group.variantId}"/>
                                                    <c:param name="scope" value="all"/>
                                                </c:url>
                                                <a href="<c:out value='${manageSkus}'/>">Kiểm tra SKU của biến thể</a>
                                            </c:otherwise>
                                        </c:choose>
                                    </div>
                                </c:forEach>
                            </c:if>
                            <c:if test="${status eq 'SHIPPING' and order.paymentMethod eq 'COD' and order.totalAmount gt 0}">
                                <p class="alert alert-info">Chỉ xác nhận khi đã giao hàng và thu đủ <strong><fmt:formatNumber value="${order.totalAmount}"/> ₫</strong> tiền COD.</p>
                            </c:if>
                            <c:if test="${status eq 'PACKING'}"><label class="form-label">Nhân viên giao hàng</label>
<select class="form-select mb-2" name="courierId" required>
    <option value="">Chọn nhân viên</option>
    <c:forEach var="courier" items="${couriers}"><option value="${courier.id}"><c:out value="${courier.name}"/></option></c:forEach>
</select>
<c:if test="${empty couriers}"><p class="text-warning">Chưa có nhân viên giao hàng đang hoạt động. Vui lòng liên hệ Admin để thêm nhân viên.</p></c:if></c:if>
                            <div class="so-action-footer">
                                <c:if test="${status eq 'PENDING_CONFIRMATION'}"><p id="skuSelectionStatus" role="status" data-blocked="${skuBlocked}">Chọn đủ mã SKU để xác nhận.</p></c:if>
                                <div class="so-action-buttons">
                                    <c:if test="${canStaffCancel}"><button type="button" class="btn btn-outline-danger" data-action="cancel">Hủy đơn hàng</button></c:if>
                            <button id="orderAdvanceSubmit" type="submit" class="btn btn-primary" ${skuBlocked ? 'disabled' : ''}>
                                <c:choose>
                                    <c:when test="${status eq 'PENDING_CONFIRMATION'}">Xác nhận đơn hàng</c:when>
                                    <c:when test="${status eq 'CONFIRMED'}">Chuyển sang đóng gói</c:when>
                                    <c:when test="${status eq 'PACKING'}">Chuyển sang giao hàng</c:when>
                                    <c:otherwise>Xác nhận giao thành công</c:otherwise>
                                </c:choose>
                            </button>
                                </div>
                            </div>
                        </form>
                        <c:if test="${status eq 'PENDING_CONFIRMATION'}">
                            <c:forEach var="group" items="${skuGroups}">
                                <c:if test="${group.stockShort}">
                                    <form id="stockRequest-${group.variantId}" method="post" action="${ctx}/admin/orders">
                                        <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                                        <input type="hidden" name="orderId" value="${order.orderId}">
                                        <input type="hidden" name="variantId" value="${group.variantId}">
                                        <input type="hidden" name="action" value="requestStock">
                                    </form>
                                </c:if>
                            </c:forEach>
                        </c:if>
                    </c:if>
                    <c:if test="${canStaffCancel and not canAdvanceOrder}"><button type="button" class="btn btn-outline-danger" data-action="cancel">Hủy đơn hàng</button></c:if>
                    <c:if test="${paidOnline and (canStaffCancel or pendingCancel)}"><p class="so-muted mt-3 mb-0">Chấp nhận hủy đơn đã thanh toán VNPay sẽ tạo hồ sơ chờ hoàn tiền trong Quản lý hoàn tiền. Tiền chưa được hoàn tự động.</p></c:if>
                </section>
            </c:if>
        </div>
        <aside class="so-stack">
            <section class="so-panel so-info so-delivery">
                <h2><i class="bi bi-truck" aria-hidden="true"></i>Thông tin giao hàng</h2>
                <dl class="so-detail-fields">
                    <div><dt>Người nhận</dt><dd><c:out value="${order.recipientName}" default="Chưa cập nhật"/></dd></div>
                    <div><dt>Điện thoại</dt><dd><c:out value="${order.recipientPhone}" default="Chưa cập nhật"/></dd></div>
                    <div><dt>Địa chỉ</dt><dd><c:out value="${order.shippingAddress}" default="Chưa cập nhật"/></dd></div>
                </dl>
                <div class="so-payment-info">
                    <h2><i class="bi bi-credit-card" aria-hidden="true"></i>Thanh toán</h2>
                    <div class="so-payment-row"><strong><c:out value="${order.paymentMethod}"/></strong><span class="so-payment-status" data-state="<c:out value='${order.paymentStatus}'/>"><c:out value="${paymentLabels[order.paymentStatus]}" default="${order.paymentStatus}"/></span></div>
                    <c:if test="${status eq 'PENDING_PAYMENT' and not empty order.paymentExpiresAt}"><small>Hạn thanh toán <fmt:formatDate value="${order.paymentExpiresAt}" pattern="HH:mm · dd/MM/yyyy" timeZone="Asia/Ho_Chi_Minh"/></small></c:if>
                </div>
            </section>
            <section class="so-panel so-info">
                <h2><i class="bi bi-clock-history" aria-hidden="true"></i>Lịch sử xử lý</h2>
                <c:if test="${empty history}">Chưa có lịch sử xử lý.</c:if>
                <ol class="so-history">
                    <c:forEach var="entry" items="${history}">
                        <c:set var="approved" value="${entry.status eq 'CANCELLED' and entry.actor eq 'STAFF' and order.cancelRequestStatus eq 'APPROVED'}"/>
                        <li>
                            <strong>
                                <c:choose>
                                    <c:when test="${approved}">Đã duyệt hủy đơn</c:when>
                                    <c:when test="${entry.status eq entry.oldStatus and entry.actor eq 'CUSTOMER'}">Đã gửi yêu cầu hủy</c:when>
                                    <c:when test="${entry.status eq entry.oldStatus and entry.actor eq 'STAFF'}">Đã từ chối yêu cầu hủy</c:when>
                                    <c:otherwise><c:out value="${statusLabels[entry.status]}" default="${entry.status}"/></c:otherwise>
                                </c:choose>
                            </strong>
                            <small>
                                <fmt:formatDate value="${entry.updatedAt}" pattern="dd/MM/yyyy · HH:mm"/>
                                <c:choose>
                                    <c:when test="${entry.actor eq 'STAFF'}"> · Nhân viên</c:when>
                                    <c:when test="${entry.actor eq 'CUSTOMER'}"> · Khách hàng</c:when>
                                    <c:when test="${entry.actor eq 'SYSTEM'}"> · Hệ thống</c:when>
                                    <c:otherwise><c:out value="${entry.actor}"/></c:otherwise>
                                </c:choose>
                                <c:if test="${not empty entry.actorName}"> · <c:out value="${entry.actorName}"/></c:if>
                            </small>
                            <c:out value="${approved and not empty order.cancelReviewNote ? order.cancelReviewNote : entry.reason}"/>
                        </li>
                    </c:forEach>
                </ol>
            </section>
        </aside>
    </div>

    <%-- UC-16.5: Submit a cancellation decision against the displayed request version. --%>
    <c:if test="${pendingCancel or canStaffCancel}">
        <dialog id="cancelDialog" aria-labelledby="decisionTitle">
            <form method="post" action="${ctx}/admin/orders">
                <h2 id="decisionTitle"></h2>
                <input type="hidden" name="csrfToken" value="${sessionScope.staffOrderToken}">
                <input type="hidden" name="orderId" value="${order.orderId}">
                <input type="hidden" name="action" id="cancelAction">
                <input type="hidden" name="cancelRequestVersion" value="<c:out value='${order.cancelRequestVersion}'/>">
                <label for="staffCancelReason">Lý do xử lý (1–500 ký tự)</label>
                <textarea class="form-control mt-2 mb-3" id="staffCancelReason" name="reason" rows="4" maxlength="500" required autofocus></textarea>
                <div class="d-flex justify-content-end gap-2">
                    <button type="button" id="closeDecision" class="btn btn-light">Quay lại</button>
                    <button type="submit" id="confirmDecision" class="btn btn-danger"></button>
                </div>
            </form>
        </dialog>
    </c:if>
</section>

</div>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
