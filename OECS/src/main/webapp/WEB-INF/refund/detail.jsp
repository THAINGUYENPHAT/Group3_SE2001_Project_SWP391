<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="refund-detail"/>
<c:set var="orderTitle" value="Chi tiết hoàn tiền #RF${refundCase.refundId}"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<div class="management-screen">

<fmt:setLocale value="vi_VN"/>

<div class="dashboard-heading management-page-heading">
    <div>
        <h1>Chi tiết hoàn tiền #RF${refundCase.refundId}</h1>
        <p class="dashboard-subtitle">Thông tin hồ sơ và tiến độ xử lý hoàn tiền</p>
    </div>

    <div class="d-flex gap-2 flex-wrap">

        <c:if test="${sessionScope.loggedInUser.adminOrStaff}">
            <a class="btn btn-outline-primary btn-sm"
               href="${pageContext.request.contextPath}/admin/orders/detail?id=${refundCase.orderId}">Xem đơn hàng</a>
        </c:if>
    </div>
</div>

<%@include file="/WEB-INF/refund/notice.jspf"%>

<c:if test="${not empty refundSuccess}">
    <div class="alert alert-success alert-dismissible fade show" role="alert">
        <i class="bi bi-check-circle me-2"></i>
        <c:out value="${refundSuccess}"/>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    </div>
</c:if>

<c:if test="${not empty refundError}">
    <div class="alert alert-danger alert-dismissible fade show" role="alert">
        <i class="bi bi-exclamation-triangle me-2"></i>
        <c:out value="${refundError}"/>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    </div>
</c:if>

<div class="dashboard-kpis">
    <div class="dashboard-kpi">
        <div>
            <div class="dashboard-kpi-label">Số tiền hoàn của hồ sơ này</div>
            <div class="dashboard-kpi-value money">
                <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <div>
            <c:choose>
                <c:when test="${refundCase.refundReason eq 'RETURN'}">
                    <div class="dashboard-kpi-label">SKU hoàn trả</div>
                    <div class="dashboard-kpi-value" style="overflow-wrap: anywhere;">
                        <c:out value="${refundProduct.skuCode}" default="Cần đối soát"/>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="dashboard-kpi-label">Tổng tiền đơn hàng</div>
                    <div class="dashboard-kpi-value money">
                        <c:choose>
                            <c:when test="${not empty order}">
                                <fmt:formatNumber value="${order.totalAmount}" pattern="#,##0.##"/> đ
                            </c:when>
                            <c:otherwise>—</c:otherwise>
                        </c:choose>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>

    <div class="dashboard-kpi">
        <div>
            <div class="dashboard-kpi-label">Phương thức thanh toán gốc</div>
            <div class="dashboard-kpi-value">
                <c:out value="${refundCase.refundMethod}"/>
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <div>
            <div class="dashboard-kpi-label">Trạng thái hoàn tiền</div>
            <div class="dashboard-kpi-value">
                <c:choose>
                    <c:when test="${refundCase.refundStatus eq 'PENDING'}">
                        <span class="text-warning">Chờ xử lý</span>
                    </c:when>
                    <c:when test="${refundCase.refundStatus eq 'SUCCESS'}">
                        <span class="text-success">Thành công</span>
                    </c:when>
                    <c:when test="${refundCase.refundStatus eq 'FAILED'}">
                        <span class="text-danger">Thất bại</span>
                    </c:when>
                    <c:otherwise>
                        <c:out value="${refundCase.refundStatus}"/>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>
    </div>
</div>

<!-- Thông tin đơn hàng -->
<section class="dashboard-panel">
    <div class="dashboard-panel-heading">
        <h2>Thông tin đơn hàng</h2>
    </div>

    <div class="dashboard-panel-body">
        <c:choose>
            <c:when test="${not empty order}">
                <dl class="row g-0 rounded bg-light px-3 pt-3 mb-0">
                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã đơn hàng</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">#DH${order.orderId}</dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Người nhận hàng</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${order.recipientName}"/></dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Điện thoại</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${order.recipientPhone}"/></dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Địa chỉ giao hàng</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${order.shippingAddress}"/></dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Ngày đặt hàng</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                        <fmt:formatDate value="${order.createdAt}" pattern="dd/MM/yyyy HH:mm"/>
                    </dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Trạng thái đơn</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                        <c:out value="${empty statusLabels[order.orderStatus] ? order.orderStatus : statusLabels[order.orderStatus]}"/>
                    </dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Phương thức thanh toán</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${order.paymentMethod}"/></dd>

                    <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Trạng thái thanh toán</dt>
                    <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${order.paymentStatus}"/></dd>
                </dl>
            </c:when>

            <c:otherwise>
                <p class="text-muted mb-0">Không tìm thấy thông tin đơn hàng.</p>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<!-- Sản phẩm hoàn trả: chỉ áp dụng cho hồ sơ RETURN -->
<c:if test="${refundCase.refundReason eq 'RETURN'}">
    <section class="dashboard-panel">
        <div class="dashboard-panel-heading">
            <h2>Sản phẩm hoàn trả</h2>
        </div>
        <div class="dashboard-panel-body">
            <c:choose>
                <c:when test="${not empty refundProduct}">
                    <dl class="row g-0 rounded-top bg-light px-3 pt-3 mb-0">
                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã yêu cầu trả hàng</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">#<c:out value="${refundProduct.requestId}"/></dd>

                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Sản phẩm</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${refundProduct.productName}" default="—"/></dd>

                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã SKU</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${refundProduct.skuCode}" default="—"/></dd>

                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Số lượng trả</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break"><c:out value="${refundProduct.quantity}"/></dd>
                    </dl>
                    <dl class="row g-0 mb-3 bg-light rounded-bottom border-top p-3 align-items-center">
                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-bold">Đơn giá mua ban đầu</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-bold text-primary fs-5 mb-0">
                            <fmt:formatNumber value="${refundProduct.purchasePrice}" pattern="#,##0.##"/> đ
                        </dd>
                    </dl>

                    <h3 class="h6 fw-bold mb-3">Chi tiết số tiền hoàn</h3>
                    <c:if test="${not empty refundProduct.refundCalculationError}">
                        <div class="alert alert-warning" role="alert">
                            <c:out value="${refundProduct.refundCalculationError}"/>
                            Vui lòng đối soát trước khi thực hiện hoàn tiền.
                        </div>
                    </c:if>
                    <dl class="row g-0 mb-0 rounded-top bg-light px-3 pt-3">
                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Giá trị SKU trả lại trước giảm giá</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3">
                            <fmt:formatNumber value="${refundProduct.returnGross}" pattern="#,##0.##"/> đ
                        </dd>

                        <c:if test="${empty refundProduct.refundCalculationError}">
                            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Voucher phân bổ</dt>
                            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3">
                                <c:if test="${refundProduct.allocatedDiscount gt 0}">−</c:if><fmt:formatNumber value="${refundProduct.allocatedDiscount}" pattern="#,##0.##"/> đ
                            </dd>

                            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Tiền hoàn hàng hóa sau giảm giá</dt>
                            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3">
                                <fmt:formatNumber value="${refundProduct.merchandiseRefund}" pattern="#,##0.##"/> đ
                            </dd>

                            <c:if test="${refundProduct.shippingRefund gt 0}">
                            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Phí vận chuyển được hoàn</dt>
                            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3">
                                <fmt:formatNumber value="${refundProduct.shippingRefund}" pattern="#,##0.##"/> đ
                            </dd></c:if>
                        </c:if>

                    </dl>
                    <dl class="row g-0 mb-0 bg-light rounded-bottom border-top p-3 align-items-center">
                        <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-bold">Tổng tiền hoàn của hồ sơ này</dt>
                        <dd class="col-sm-6 col-lg-7 col-xl-8 fw-bold text-primary fs-5 mb-0">
                            <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
                        </dd>
                    </dl>
                </c:when>
                <c:otherwise>
                    <div class="alert alert-warning mb-0" role="alert">
                        Không xác định được SKU tương ứng với hồ sơ hoàn tiền này.
                        Vui lòng đối soát trước khi thực hiện hoàn tiền.
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</c:if>

<c:if test="${refundCase.refundReason eq 'ORDER_CANCELLED'
        or refundCase.refundReason eq 'PAYMENT_EXCEPTION'}">

    <section class="dashboard-panel">
        <div class="dashboard-panel-heading">
            <h2>Giao dịch thanh toán liên quan</h2>
        </div>

        <div class="dashboard-panel-body">
            ...
        </div>
    </section>

</c:if>

<!-- Thông tin hoàn tiền -->
<section class="dashboard-panel">
    <div class="dashboard-panel-heading">
        <h2>Thông tin hoàn tiền</h2>
    </div>

    <div class="dashboard-panel-body">
        <dl class="row g-0 rounded-top bg-light px-3 pt-3 mb-0">
            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã hoàn tiền</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">#RF${refundCase.refundId}</dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Lý do hoàn tiền</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:choose>
                    <c:when test="${refundCase.refundReason eq 'RETURN'}">Trả hàng</c:when>
                    <c:when test="${refundCase.refundReason eq 'ORDER_CANCELLED'}">Hủy đơn hàng</c:when>
                    <c:when test="${refundCase.refundReason eq 'PAYMENT_EXCEPTION'}">Bất thường thanh toán</c:when>
                    <c:otherwise><c:out value="${refundCase.refundReason}"/></c:otherwise>
                </c:choose>
            </dd>

            <c:if test="${not empty refundCase.requestProductId}">
                <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã chi tiết sản phẩm trả lại</dt>
                <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">${refundCase.requestProductId}</dd>
            </c:if>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Giao dịch thanh toán gốc</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:out value="${refundCase.transactionId}" default="—"/>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Trạng thái</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:choose>
                    <c:when test="${refundCase.refundStatus eq 'PENDING'}">
                        <span class="badge bg-warning text-dark">Chờ xử lý</span>
                    </c:when>
                    <c:when test="${refundCase.refundStatus eq 'SUCCESS'}">
                        <span class="badge bg-success">Thành công</span>
                    </c:when>
                    <c:when test="${refundCase.refundStatus eq 'FAILED'}">
                        <span class="badge bg-danger">Thất bại</span>
                    </c:when>
                    <c:otherwise><c:out value="${refundCase.refundStatus}"/></c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Mã giao dịch hoàn tiền</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:out value="${refundCase.referenceCode}" default="Chưa có"/>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Người tạo hồ sơ</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:choose>
                    <c:when test="${not empty refundCase.createdByEmployeeId}">
                        EMP<fmt:formatNumber value="${refundCase.createdByEmployeeId}" pattern="0000" groupingUsed="false"/>
                    </c:when>
                    <c:otherwise>Hệ thống</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Ngày tạo</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <fmt:formatDate value="${refundCase.createdAt}" pattern="dd/MM/yyyy HH:mm"/>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Nhân viên xử lý</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:choose>
                    <c:when test="${not empty refundCase.processedByEmployeeId}">
                        EMP<fmt:formatNumber value="${refundCase.processedByEmployeeId}" pattern="0000" groupingUsed="false"/>
                    </c:when>
                    <c:otherwise>Chưa xử lý</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Thời gian xử lý gần nhất</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break">
                <c:choose>
                    <c:when test="${not empty refundCase.processedAt}">
                        <fmt:formatDate value="${refundCase.processedAt}" pattern="dd/MM/yyyy HH:mm"/>
                    </c:when>
                    <c:otherwise>—</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-normal text-secondary">Ghi chú</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-medium mb-3 text-break" style="white-space: pre-wrap;"><c:out value="${refundCase.note}" default="—"/></dd>
        </dl>
        <dl class="row g-0 mb-0 bg-light rounded-bottom border-top p-3 align-items-center">
            <dt class="col-sm-6 col-lg-5 col-xl-4 pe-3 fw-bold">Số tiền hoàn</dt>
            <dd class="col-sm-6 col-lg-7 col-xl-8 fw-bold text-primary fs-5 mb-0">
                <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
            </dd>
        </dl>
    </div>
</section>

<!-- Cập nhật trạng thái hoàn tiền -->
<c:if test="${sessionScope.loggedInUser.adminOrStaff}">
    <section class="dashboard-panel">
        <div class="dashboard-panel-heading">
            <h2>Cập nhật trạng thái hoàn tiền</h2>
        </div>

        <div class="dashboard-panel-body">
            <c:choose>
                <c:when test="${refundCase.refundStatus eq 'SUCCESS'}">
                    <div class="alert alert-success mb-0">
                        <i class="bi bi-check-circle me-2"></i>
                        Hồ sơ đã hoàn tiền thành công và không thể thay đổi trạng thái.
                    </div>
                </c:when>

                <c:when test="${refundCase.refundStatus eq 'PENDING' or refundCase.refundStatus eq 'FAILED'}">
                    <form id="refundStatusForm" method="post"
                          action="${pageContext.request.contextPath}/staff/refunds"
                          data-has-refund-amount="${refundCase.refundAmount gt 0}">
                        <input type="hidden" name="refundId" value="${refundCase.refundId}">
                        <input type="hidden" name="currentStatus" value="${refundCase.refundStatus}">
                        <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.refundCsrfToken}'/>">

                        <div class="mb-3">
                            <label for="newStatus" class="form-label">
                                Kết quả hoàn tiền <span class="text-danger">*</span>
                            </label>
                            <select id="newStatus" name="newStatus" class="form-select" required>
                                <option value="">-- Chọn kết quả --</option>
                                <option value="SUCCESS">Thành công</option>
                                <c:if test="${refundCase.refundStatus eq 'PENDING'}">
                                    <option value="FAILED">Thất bại</option>
                                </c:if>
                            </select>
                        </div>

                        <c:if test="${refundCase.refundStatus eq 'FAILED'}">
                            <div class="alert alert-warning small">
                                Chỉ thực hiện hoàn tiền lại sau khi xác minh giao dịch trước thực sự thất bại.
                            </div>
                        </c:if>

                        <div class="mb-3" id="referenceCodeGroup" hidden>
                            <label for="referenceCode" class="form-label">
                                Mã giao dịch hoàn tiền
                                <span id="referenceRequired" class="text-danger" hidden>*</span>
                            </label>
                            <input type="text" id="referenceCode" name="referenceCode"
                                   class="form-control" maxlength="150" disabled
                                   placeholder="Nhập mã giao dịch hoặc mã chứng từ hoàn tiền">
                        </div>

                        <div class="mb-3">
                            <label for="refundNote" class="form-label" id="noteLabel">Ghi chú (không bắt buộc)</label>
                            <textarea id="refundNote" name="note" class="form-control"
                                      rows="2" maxlength="1000" placeholder="Nhập ghi chú nếu cần"></textarea>
                        </div>

                        <button type="submit" class="btn btn-primary">
                            <i class="bi bi-check-lg me-1"></i> Lưu trạng thái
                        </button>
                    </form>
                </c:when>

                <c:otherwise>
                    <div class="alert alert-warning mb-0">
                        Trạng thái hồ sơ không hợp lệ. Vui lòng kiểm tra lại dữ liệu.
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</c:if>


</div>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
