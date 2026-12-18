<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<c:set var="orderLayout" value="management"/>
<c:set var="orderPage" value="refunds"/>
<c:set var="orderTitle" value="Quản lý hoàn tiền"/>
<%@ include file="/WEB-INF/include/order-header.jspf" %>
<div class="management-screen">
<div class="management-list-page">

<fmt:setLocale value="vi_VN"/>

<div class="dashboard-heading management-page-heading">
    <div>
        <h1>Quản lý hoàn tiền</h1>
        <p class="dashboard-subtitle">Theo dõi và quản lý các hồ sơ hoàn tiền</p>
    </div>
</div>

<%@include file="/WEB-INF/refund/notice.jspf"%>

<div class="dashboard-kpis">
    <div class="dashboard-kpi">
        <span class="dashboard-kpi-icon">
            <i class="bi bi-cash-coin" aria-hidden="true"></i>
        </span>
        <div>
            <div class="dashboard-kpi-label">Tổng hồ sơ</div>
            <div class="dashboard-kpi-value">
                <fmt:formatNumber value="${refundSummary.total}"/>
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <span class="dashboard-kpi-icon warning">
            <i class="bi bi-clock" aria-hidden="true"></i>
        </span>
        <div>
            <div class="dashboard-kpi-label">Chờ xử lý</div>
            <div class="dashboard-kpi-value">
                <fmt:formatNumber value="${refundSummary.pending}"/>
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <span class="dashboard-kpi-icon">
            <i class="bi bi-check-circle" aria-hidden="true"></i>
        </span>
        <div>
            <div class="dashboard-kpi-label">Hoàn tiền thành công</div>
            <div class="dashboard-kpi-value">
                <fmt:formatNumber value="${refundSummary.success}"/>
            </div>
        </div>
    </div>

    <div class="dashboard-kpi">
        <span class="dashboard-kpi-icon warning">
            <i class="bi bi-x-circle" aria-hidden="true"></i>
        </span>
        <div>
            <div class="dashboard-kpi-label">Hoàn tiền thất bại</div>
            <div class="dashboard-kpi-value">
                <fmt:formatNumber value="${refundSummary.failed}"/>
            </div>
        </div>
    </div>
</div>

<section class="dashboard-panel" aria-labelledby="refund-list-heading">
    <div class="dashboard-panel-heading">
        <h2 id="refund-list-heading">Danh sách hoàn tiền</h2>

        <form method="get" action="${pageContext.request.contextPath}/staff/refunds" class="management-filters">

<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" id="refund-keyword" name="keyword"
                       class="form-control" maxlength="100"
                       value="<c:out value='${keyword}'/>" placeholder="Mã hoàn tiền, mã đơn, khách hàng..."></span></label><label class="management-filter-field"><span>Lý do</span><select id="refund-reason" name="reason" class="form-select">
                    <option value="ALL" ${reasonFilter eq 'ALL' ? 'selected' : ''}>Tất cả lý do</option>
                    <option value="RETURN" ${reasonFilter eq 'RETURN' ? 'selected' : ''}>Trả hàng</option>
                    <option value="ORDER_CANCELLED" ${reasonFilter eq 'ORDER_CANCELLED' ? 'selected' : ''}>Hủy đơn hàng</option>
                    <option value="PAYMENT_EXCEPTION" ${reasonFilter eq 'PAYMENT_EXCEPTION' ? 'selected' : ''}>Bất thường thanh toán</option>
                </select></label><label class="management-filter-field"><span>Trạng thái</span><select id="refund-status" name="status" class="form-select">
                    <option value="ALL" ${statusFilter eq 'ALL' ? 'selected' : ''}>Tất cả trạng thái</option>
                    <option value="PENDING" ${statusFilter eq 'PENDING' ? 'selected' : ''}>Chờ xử lý</option>
                    <option value="SUCCESS" ${statusFilter eq 'SUCCESS' ? 'selected' : ''}>Thành công</option>
                    <option value="FAILED" ${statusFilter eq 'FAILED' ? 'selected' : ''}>Thất bại</option>
                </select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/staff/refunds"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
    </div>

    <div class="dashboard-panel-body table-responsive">
        <table class="dashboard-table">
            <thead>
                <tr>
                    <th>Mã hoàn tiền</th>
                    <th>Đơn hàng</th>
                    <th>Sản phẩm / SKU</th>
                    <th>Lý do hoàn tiền</th>
                    <th>Phương thức thanh toán</th>
                    <th class="text-end">Số tiền hoàn</th>
                    <th>Trạng thái</th>
                    <th>Ngày tạo</th>
                    <th class="text-end">Thao tác</th>
                </tr>
            </thead>

            <tbody>
                <c:forEach var="item" items="${refundCases}">
                    <c:set var="refundProduct" value="${refundProducts[item.refundId]}"/>
                    <tr>
                        <td>
                            <a class="record-link" href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;refundId=${item.refundId}">
                                #RF${item.refundId}
                            </a>
                        </td>

                        <td>#DH${item.orderId}</td>

                        <td>
                            <c:choose>
                                <c:when test="${item.refundReason eq 'RETURN' and not empty refundProduct}">
                                    <div class="fw-semibold">
                                        <c:out value="${refundProduct.productName}" default="Sản phẩm"/>
                                    </div>
                                    <div class="small text-muted">
                                        SKU: <c:out value="${refundProduct.skuCode}" default="Chưa xác định"/>
                                        · SL: <c:out value="${refundProduct.quantity}"/>
                                    </div>
                                </c:when>
                                <c:when test="${item.refundReason eq 'RETURN'}">
                                    <span class="text-warning small">Cần đối soát SKU</span>
                                </c:when>
                                <c:when test="${item.refundReason eq 'ORDER_CANCELLED'}">
                                    <span class="text-muted small">
                                        Toàn bộ đơn hàng
                                    </span>
                                </c:when>
                                <c:when test="${item.refundReason eq 'PAYMENT_EXCEPTION'}">
                                    <span class="text-muted small">
                                        Giao dịch thanh toán
                                    </span>
                                </c:when>
                                <c:otherwise>
                                    <span class="text-muted small">Không áp dụng</span>
                                </c:otherwise>
                            </c:choose>
                        </td>

                        <td>
                            <c:choose>
                                <c:when test="${item.refundReason eq 'RETURN'}">Trả hàng</c:when>
                                <c:when test="${item.refundReason eq 'ORDER_CANCELLED'}">Hủy đơn hàng</c:when>
                                <c:when test="${item.refundReason eq 'PAYMENT_EXCEPTION'}">Bất thường thanh toán</c:when>
                                <c:otherwise>
                                    <c:out value="${item.refundReason}"/>
                                </c:otherwise>
                            </c:choose>
                        </td>

                        <td>
                            <c:out value="${item.refundMethod}"/>
                        </td>

                        <td class="money text-end">
                            <fmt:formatNumber value="${item.refundAmount}" pattern="#,##0"/> đ
                        </td>

                        <td>
                            <c:choose>
                                <c:when test="${item.refundStatus eq 'PENDING'}">
                                    <span class="badge bg-warning text-dark">Chờ xử lý</span>
                                </c:when>

                                <c:when test="${item.refundStatus eq 'SUCCESS'}">
                                    <span class="badge bg-success">Thành công</span>
                                </c:when>

                                <c:when test="${item.refundStatus eq 'FAILED'}">
                                    <span class="badge bg-danger">Thất bại</span>
                                </c:when>

                                <c:otherwise>
                                    <c:out value="${item.refundStatus}"/>
                                </c:otherwise>
                            </c:choose>
                        </td>

                        <td>
                            <fmt:formatDate value="${item.createdAt}" pattern="dd/MM/yyyy HH:mm" timeZone="GMT+07:00"/>
                        </td>

                        <td class="text-end">
                            <a class="btn btn-outline-primary btn-sm text-nowrap management-action"
                               href="${pageContext.request.contextPath}/staff/refunds?view=detail&amp;refundId=${item.refundId}" title="Chi tiết" aria-label="Chi tiết"><i class="bi bi-eye" aria-hidden="true"></i><span class="visually-hidden">Chi tiết</span></a>
                        </td>
                    </tr>
                </c:forEach>

                <c:if test="${empty refundCases}">
                    <tr>
                        <td colspan="9" class="dashboard-empty">
                            Không có hồ sơ hoàn tiền phù hợp bộ lọc.
                        </td>
                    </tr>
                </c:if>
            </tbody>
        </table>

        <div class="d-flex justify-content-between align-items-center gap-2 flex-wrap mt-3">
            <span class="small text-muted">
                <fmt:formatNumber value="${totalCases}"/> hồ sơ · Trang ${currentPage}/${totalPages}
            </span>

            <div class="d-flex gap-2">
                <c:if test="${currentPage gt 1}">
                    <c:url var="previousRefundPage" value="/staff/refunds">
                        <c:param name="keyword" value="${keyword}"/>
                        <c:param name="reason" value="${reasonFilter}"/>
                        <c:param name="status" value="${statusFilter}"/>
                        <c:param name="page" value="${currentPage - 1}"/>
                    </c:url>
                    <a class="btn btn-outline-secondary btn-sm" href="<c:out value='${previousRefundPage}'/>">
                        Trang trước
                    </a>
                </c:if>

                <c:if test="${currentPage lt totalPages}">
                    <c:url var="nextRefundPage" value="/staff/refunds">
                        <c:param name="keyword" value="${keyword}"/>
                        <c:param name="reason" value="${reasonFilter}"/>
                        <c:param name="status" value="${statusFilter}"/>
                        <c:param name="page" value="${currentPage + 1}"/>
                    </c:url>
                    <a class="btn btn-outline-secondary btn-sm" href="<c:out value='${nextRefundPage}'/>">
                        Trang sau
                    </a>
                </c:if>
            </div>
        </div>
    </div>
</section>


</div>

</div>
<%@include file="/WEB-INF/include/order-footer.jspf"%>
