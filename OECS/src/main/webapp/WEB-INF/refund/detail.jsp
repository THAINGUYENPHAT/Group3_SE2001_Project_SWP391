<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<fmt:setLocale value="vi_VN"/>

<div class="dashboard-heading">
    <div>
        <h1>Chi tiết hoàn tiền #RF${refundCase.refundId}</h1>
        <p class="dashboard-subtitle">Thông tin hồ sơ và tiến độ xử lý hoàn tiền</p>
    </div>

    <div class="d-flex gap-2 flex-wrap">
        <a class="btn btn-outline-secondary btn-sm"
           href="${pageContext.request.contextPath}/staff/refunds">Về danh sách</a>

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
                    <c:when test="${refundCase.refundStatus eq 'PROCESSING'}">
                        <span class="text-primary">Đang xử lý</span>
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
                    <c:when test="${refundCase.refundStatus eq 'PROCESSING'}">
                        <span class="badge bg-primary">Đang xử lý</span>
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

            <dt class="col-sm-3">Mã đối soát hoàn tiền</dt>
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

                <c:otherwise>
                    <form id="refundStatusForm" method="post"
                          action="${pageContext.request.contextPath}/staff/refunds">

                        <input type="hidden" name="refundId" value="${refundCase.refundId}">
                        <input type="hidden" name="currentStatus" value="${refundCase.refundStatus}">
                        <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.refundCsrfToken}'/>">

                        <div class="row mb-3">
                            <div class="col-md-6">
                                <label class="form-label">Trạng thái hiện tại</label>
                                <div class="form-control bg-light">
                                    <c:choose>
                                        <c:when test="${refundCase.refundStatus eq 'PENDING'}">
                                            Chờ xử lý
                                        </c:when>
                                        <c:when test="${refundCase.refundStatus eq 'PROCESSING'}">
                                            Đang xử lý
                                        </c:when>
                                        <c:when test="${refundCase.refundStatus eq 'FAILED'}">
                                            Thất bại
                                        </c:when>
                                    </c:choose>
                                </div>
                            </div>

                            <div class="col-md-6">
                                <label for="newStatus" class="form-label">
                                    Trạng thái mới <span class="text-danger">*</span>
                                </label>

                                <select id="newStatus" name="newStatus"
                                        class="form-select" required>

                                    <option value="">-- Chọn trạng thái --</option>

                                    <c:choose>
                                        <c:when test="${refundCase.refundStatus eq 'PENDING'}">
                                            <option value="PROCESSING">Đang xử lý</option>
                                        </c:when>

                                        <c:when test="${refundCase.refundStatus eq 'PROCESSING'}">
                                            <option value="SUCCESS">Thành công</option>
                                            <option value="FAILED">Thất bại</option>
                                        </c:when>

                                        <c:when test="${refundCase.refundStatus eq 'FAILED'}">
                                            <option value="PROCESSING">Xử lý lại</option>
                                        </c:when>
                                    </c:choose>
                                </select>
                            </div>
                        </div>

                        <div class="mb-3">
                            <label class="form-label">Số tiền hoàn</label>
                            <div class="form-control bg-light fw-bold">
                                <fmt:formatNumber value="${refundCase.refundAmount}" pattern="#,##0.##"/> đ
                            </div>
                        </div>

                        <div class="mb-3" id="referenceCodeGroup" hidden>
                            <label for="referenceCode" class="form-label">
                                Mã đối soát hoàn tiền
                                <span id="referenceRequired" class="text-danger" hidden>*</span>
                            </label>

                            <input type="text" id="referenceCode" name="referenceCode"
                                   class="form-control" maxlength="150"
                                   placeholder="Nhập mã giao dịch hoặc mã chứng từ hoàn tiền">

                            <div class="form-text">
                                Mã chứng từ xác nhận giao dịch hoàn tiền thực tế.
                            </div>
                        </div>

                        <div class="mb-3">
                            <label for="refundNote" class="form-label">
                                Ghi chú xử lý
                                <span id="noteRequired" class="text-danger" hidden>*</span>
                            </label>

                            <textarea id="refundNote" name="note" class="form-control"
                                      rows="4" maxlength="1000"
                                      placeholder="Nhập nội dung xử lý hoàn tiền"></textarea>
                        </div>

                        <div class="mb-3" id="refundConfirmationGroup" hidden>
                            <div class="form-check">
                                <input type="checkbox" class="form-check-input"
                                       id="refundConfirmed" name="confirmed" value="true">

                                <label class="form-check-label" for="refundConfirmed"
                                       id="refundConfirmationLabel">
                                    Tôi đã xác minh kết quả hoàn tiền thực tế.
                                </label>
                            </div>
                        </div>

                        <div class="alert alert-warning" id="refundStatusWarning" hidden></div>

                        <div class="d-flex gap-2">
                            <button type="submit" class="btn btn-primary">
                                <i class="bi bi-check-lg me-1"></i>
                                Lưu trạng thái
                            </button>

                            <a class="btn btn-outline-secondary"
                               href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;refundId=${refundCase.refundId}">
                                Hủy
                            </a>
                        </div>
                    </form>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</c:if>

<script>
    document.addEventListener('DOMContentLoaded', function () {
        const form = document.getElementById('refundStatusForm');

        if (form) {
            const currentStatus = '${refundCase.refundStatus}';
            const hasRefundAmount = ${refundCase.refundAmount gt 0};

            const newStatus = document.getElementById('newStatus');
            const referenceCode = document.getElementById('referenceCode');
            const referenceCodeGroup = document.getElementById('referenceCodeGroup');
            const referenceRequired = document.getElementById('referenceRequired');

            const note = document.getElementById('refundNote');
            const noteRequired = document.getElementById('noteRequired');

            const confirmed = document.getElementById('refundConfirmed');
            const confirmationGroup = document.getElementById('refundConfirmationGroup');
            const confirmationLabel = document.getElementById('refundConfirmationLabel');

            const warning = document.getElementById('refundStatusWarning');

            function updateForm() {
                const success = newStatus.value === 'SUCCESS';
                const failed = newStatus.value === 'FAILED';
                const retry = currentStatus === 'FAILED'
                        && newStatus.value === 'PROCESSING';

                const requireConfirmation = success || failed || retry;

                referenceCodeGroup.hidden = !(success || failed);
                referenceCode.disabled = !(success || failed);
                referenceCode.required = success && hasRefundAmount;
                referenceRequired.hidden = !referenceCode.required;

                note.required = requireConfirmation;
                noteRequired.hidden = !note.required;

                confirmationGroup.hidden = !requireConfirmation;
                confirmed.disabled = !requireConfirmation;
                confirmed.required = requireConfirmation;
                confirmed.checked = false;

                warning.hidden = false;

                if (success) {
                    confirmationLabel.textContent =
                            'Tôi xác nhận khách hàng đã nhận được khoản hoàn tiền.';

                    warning.textContent =
                            'Sau khi xác nhận thành công, trạng thái hoàn tiền không thể thay đổi.';

                } else if (failed) {
                    confirmationLabel.textContent =
                            'Tôi đã xác minh giao dịch hoàn tiền chưa thành công.';

                    warning.textContent =
                            'Chỉ xác nhận thất bại khi đã kiểm tra kết quả giao dịch thực tế.';

                } else if (retry) {
                    confirmationLabel.textContent =
                            'Tôi đã xác minh lần hoàn tiền trước chưa thành công.';

                    warning.textContent =
                            'Cần kiểm tra kỹ giao dịch trước đó để tránh hoàn tiền trùng lặp.';

                } else {
                    warning.hidden = true;
                }

                validateFields();
            }

            function validateFields() {
                referenceCode.setCustomValidity('');
                note.setCustomValidity('');

                if (referenceCode.required && referenceCode.value.trim() === '') {
                    referenceCode.setCustomValidity('Vui lòng nhập mã đối soát hoàn tiền.');
                }

                if (note.required && note.value.trim() === '') {
                    note.setCustomValidity('Vui lòng nhập ghi chú xử lý.');
                }
            }

            newStatus.addEventListener('change', updateForm);
            referenceCode.addEventListener('input', validateFields);
            note.addEventListener('input', validateFields);

            form.addEventListener('submit', function (event) {
                validateFields();

                if (!form.checkValidity()) {
                    event.preventDefault();
                    form.reportValidity();

                } else if (newStatus.value === 'SUCCESS'
                        && !window.confirm('Xác nhận khách hàng đã nhận tiền? Trạng thái này không thể thay đổi.')) {
                    event.preventDefault();
                }
            });

            updateForm();
        }
    });
</script>

<%@include file="/WEB-INF/include/footer.jsp"%>