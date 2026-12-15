<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="refund-detail"/>
<c:set var="orderTitle" value="Chi tiết hoàn tiền #RF${refundCase.refundId}"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>

<fmt:setLocale value="vi_VN"/>

<div class="dashboard-heading">
    <div>
        <h1>Chi tiết hoàn tiền #RF${refundCase.refundId}</h1>
        <p class="dashboard-subtitle">Thông tin hồ sơ và tiến độ xử lý hoàn tiền</p>
    </div>

    <div class="d-flex gap-2 flex-wrap">
        <a class="btn btn-outline-secondary btn-sm"
           data-order-back href="${pageContext.request.contextPath}/staff/refunds">Về danh sách</a>

        <c:if test="${sessionScope.loggedInUser.staff}">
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
            <div class="dashboard-kpi-label">Số tiền hoàn</div>
            <div class="dashboard-kpi-value money">
                <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <div>
            <div class="dashboard-kpi-label">Tổng tiền đơn hàng</div>
            <div class="dashboard-kpi-value money">
                <c:choose>
                    <c:when test="${not empty order}">
                        <fmt:formatNumber value="${order.totalAmount}" pattern="#,##0.##"/> đ
                    </c:when>
                    <c:otherwise>—</c:otherwise>
                </c:choose>
            </div>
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
                <dl class="row mb-0">
                    <dt class="col-sm-3">Mã đơn hàng</dt>
                    <dd class="col-sm-9">#DH${order.orderId}</dd>

                    <dt class="col-sm-3">Người nhận hàng</dt>
                    <dd class="col-sm-9"><c:out value="${order.recipientName}"/></dd>

                    <dt class="col-sm-3">Điện thoại</dt>
                    <dd class="col-sm-9"><c:out value="${order.recipientPhone}"/></dd>

                    <dt class="col-sm-3">Địa chỉ giao hàng</dt>
                    <dd class="col-sm-9"><c:out value="${order.shippingAddress}"/></dd>

                    <dt class="col-sm-3">Ngày đặt hàng</dt>
                    <dd class="col-sm-9">
                        <fmt:formatDate value="${order.createdAt}" pattern="dd/MM/yyyy HH:mm"/>
                    </dd>

                    <dt class="col-sm-3">Trạng thái đơn</dt>
                    <dd class="col-sm-9">
                        <c:out value="${empty statusLabels[order.orderStatus] ? order.orderStatus : statusLabels[order.orderStatus]}"/>
                    </dd>

                    <dt class="col-sm-3">Phương thức thanh toán</dt>
                    <dd class="col-sm-9"><c:out value="${order.paymentMethod}"/></dd>

                    <dt class="col-sm-3">Trạng thái thanh toán</dt>
                    <dd class="col-sm-9"><c:out value="${order.paymentStatus}"/></dd>

                    <dt class="col-sm-3">Tổng tiền đơn hàng</dt>
                    <dd class="col-sm-9">
                        <fmt:formatNumber value="${order.totalAmount}" pattern="#,##0.##"/> đ
                    </dd>
                </dl>
            </c:when>

            <c:otherwise>
                <p class="text-muted mb-0">Không tìm thấy thông tin đơn hàng.</p>
            </c:otherwise>
        </c:choose>
    </div>
</section>

<!-- Thông tin hoàn tiền -->
<section class="dashboard-panel">
    <div class="dashboard-panel-heading">
        <h2>Thông tin hoàn tiền</h2>
    </div>

    <div class="dashboard-panel-body">
        <dl class="row mb-0">
            <dt class="col-sm-3">Mã hoàn tiền</dt>
            <dd class="col-sm-9">#RF${refundCase.refundId}</dd>

            <dt class="col-sm-3">Lý do hoàn tiền</dt>
            <dd class="col-sm-9">
                <c:choose>
                    <c:when test="${refundCase.refundReason eq 'RETURN'}">Trả hàng</c:when>
                    <c:when test="${refundCase.refundReason eq 'ORDER_CANCELLED'}">Hủy đơn hàng</c:when>
                    <c:when test="${refundCase.refundReason eq 'PAYMENT_EXCEPTION'}">Bất thường thanh toán</c:when>
                    <c:otherwise><c:out value="${refundCase.refundReason}"/></c:otherwise>
                </c:choose>
            </dd>

            <c:if test="${not empty refundCase.requestProductId}">
                <dt class="col-sm-3">Mã chi tiết sản phẩm trả lại</dt>
                <dd class="col-sm-9">${refundCase.requestProductId}</dd>
            </c:if>

            <dt class="col-sm-3">Giao dịch thanh toán gốc</dt>
            <dd class="col-sm-9">
                <c:out value="${refundCase.transactionId}" default="—"/>
            </dd>

            <dt class="col-sm-3">Số tiền hoàn</dt>
            <dd class="col-sm-9 fw-bold">
                <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
            </dd>

            <dt class="col-sm-3">Trạng thái</dt>
            <dd class="col-sm-9">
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

            <dt class="col-sm-3">Mã giao dịch hoàn tiền</dt>
            <dd class="col-sm-9">
                <c:out value="${refundCase.referenceCode}" default="Chưa có"/>
            </dd>

            <dt class="col-sm-3">Người tạo hồ sơ</dt>
            <dd class="col-sm-9">
                <c:choose>
                    <c:when test="${not empty refundCase.createdByEmployeeId}">
                        EMP<fmt:formatNumber value="${refundCase.createdByEmployeeId}" pattern="0000" groupingUsed="false"/>
                    </c:when>
                    <c:otherwise>Hệ thống</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-3">Ngày tạo</dt>
            <dd class="col-sm-9">
                <fmt:formatDate value="${refundCase.createdAt}" pattern="dd/MM/yyyy HH:mm"/>
            </dd>

            <dt class="col-sm-3">Nhân viên xử lý</dt>
            <dd class="col-sm-9">
                <c:choose>
                    <c:when test="${not empty refundCase.processedByEmployeeId}">
                        EMP<fmt:formatNumber value="${refundCase.processedByEmployeeId}" pattern="0000" groupingUsed="false"/>
                    </c:when>
                    <c:otherwise>Chưa xử lý</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-3">Thời gian xử lý gần nhất</dt>
            <dd class="col-sm-9">
                <c:choose>
                    <c:when test="${not empty refundCase.processedAt}">
                        <fmt:formatDate value="${refundCase.processedAt}" pattern="dd/MM/yyyy HH:mm"/>
                    </c:when>
                    <c:otherwise>—</c:otherwise>
                </c:choose>
            </dd>

            <dt class="col-sm-3">Ghi chú</dt>
            <dd class="col-sm-9" style="white-space: pre-wrap;"><c:out value="${refundCase.note}" default="—"/></dd>
        </dl>
    </div>
</section>

<!-- Cập nhật trạng thái hoàn tiền -->
<c:if test="${sessionScope.loggedInUser.staff}">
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
                          data-has-refund-amount="${refundCase.refundAmount gt 0}"
                          action="${pageContext.request.contextPath}/staff/refunds">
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

<<<<<<< HEAD
<script src="${pageContext.request.contextPath}/assets/slidebar/js/management-details.js?v=2"
        data-oecs-detail="refundDetail"></script>

<%@include file="/WEB-INF/include/footer.jsp"%>
=======
<%@include file="/WEB-INF/include/order-footer.jspf"%>
>>>>>>> 510a8900166de6fc29aab0c66e48b19553f37f6b
