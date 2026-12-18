<%@ page pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen">
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<fmt:setLocale value="vi_VN"/>
<c:url var="excelReportUrl" value="/admin/report/export">
    <c:param name="startDate" value="${startDate}"/><c:param name="endDate" value="${endDate}"/><c:param name="format" value="excel"/>
</c:url>
<c:url var="pdfReportUrl" value="/admin/report/export">
    <c:param name="startDate" value="${startDate}"/><c:param name="endDate" value="${endDate}"/><c:param name="format" value="pdf"/>
</c:url>
<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/report.css?v=3">
<div class="oecs-report">
    <div class="report-heading">
        <div>
            <h1>Báo cáo doanh thu</h1>
            <p>Theo dõi doanh thu bán hàng và các khoản hoàn tiền trong kỳ.</p>
        </div>
        <c:if test="${empty filterError and empty reportError}">
            <div class="report-exports" aria-label="Xuất báo cáo">
                <a class="btn report-excel" href="<c:out value='${excelReportUrl}'/>"><i class="bi bi-file-earmark-excel" aria-hidden="true"></i> Xuất Excel</a>
                <a class="btn report-pdf" href="<c:out value='${pdfReportUrl}'/>"><i class="bi bi-file-earmark-pdf" aria-hidden="true"></i> Xuất PDF</a>
            </div>
        </c:if>
    </div>

    <section class="report-panel report-filters" aria-labelledby="report-filter-heading">
        <div class="report-filter-title"><span class="report-icon"><i class="bi bi-calendar3" aria-hidden="true"></i></span><div><h2 id="report-filter-heading">Kỳ báo cáo</h2><p>Chọn khoảng thời gian cần xem</p></div></div>
        <form id="report-filter" method="get" action="${pageContext.request.contextPath}/admin/report">
            <div><label for="startDate">Từ ngày</label><input class="form-control" id="startDate" name="startDate" type="date" value="<c:out value='${startDate}'/>" required></div>
            <span class="report-date-arrow" aria-hidden="true"><i class="bi bi-arrow-right"></i></span>
            <div><label for="endDate">Đến ngày</label><input class="form-control" id="endDate" name="endDate" type="date" value="<c:out value='${endDate}'/>" required></div>
            <button type="submit" class="btn btn-primary"><i class="bi bi-funnel" aria-hidden="true"></i> Lọc</button>
            <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/admin/report" aria-label="Đặt lại về 30 ngày gần nhất"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i> Đặt lại</a>
        </form>
        <c:if test="${not empty filterError}"><div class="alert alert-warning mb-0" role="alert"><c:out value="${filterError}"/></div></c:if>
    </section>

    <c:if test="${not empty reportError}">
        <c:url var="retryReportUrl" value="/admin/report">
            <c:param name="startDate" value="${startDate}"/>
            <c:param name="endDate" value="${endDate}"/>
        </c:url>
        <section class="report-panel report-empty" role="alert">
            <i class="bi bi-exclamation-circle" aria-hidden="true"></i>
            <strong>Không thể tải báo cáo</strong>
            <span><c:out value="${reportError}"/></span>
            <a class="btn btn-primary" href="<c:out value='${retryReportUrl}'/>"><i class="bi bi-arrow-clockwise" aria-hidden="true"></i> Thử lại</a>
        </section>
    </c:if>

    <c:if test="${empty filterError and empty reportError}">
        <fmt:parseDate value="${startDate}" pattern="yyyy-MM-dd" var="reportStart"/>
        <fmt:parseDate value="${endDate}" pattern="yyyy-MM-dd" var="reportEnd"/>
        <div class="report-period"><span><i class="bi bi-clock" aria-hidden="true"></i> <fmt:formatDate value="${reportStart}" pattern="dd/MM/yyyy"/> – <fmt:formatDate value="${reportEnd}" pattern="dd/MM/yyyy"/></span><span>Đơn vị: VNĐ <span class="report-dot">·</span> Giờ Việt Nam</span></div>

        <div class="report-summary">
            <section class="report-metric report-metric-primary" aria-label="Doanh thu sau hoàn">
                <div class="report-metric-top"><span>Doanh thu sau hoàn</span><span class="report-icon"><i class="bi bi-wallet2" aria-hidden="true"></i></span></div>
                <div class="report-amount"><fmt:formatNumber value="${totalRevenue}" pattern="#,##0.##"/><small> ₫</small></div>
                <p>Doanh thu trước hoàn − tiền hoàn</p>
            </section>
            <section class="report-metric" aria-label="Doanh thu trước hoàn">
                <div class="report-metric-top"><span>Doanh thu trước hoàn</span><span class="report-icon"><i class="bi bi-graph-up-arrow" aria-hidden="true"></i></span></div>
                <div class="report-amount"><fmt:formatNumber value="${grossRevenue}" pattern="#,##0.##"/><small> ₫</small></div>
                <p>Đơn giao thành công, đã thanh toán</p>
            </section>
            <section class="report-metric" aria-label="Tiền hoàn trong kỳ">
                <div class="report-metric-top"><span>Tiền hoàn trong kỳ</span><span class="report-icon report-icon-refund"><i class="bi bi-arrow-return-left" aria-hidden="true"></i></span></div>
                <div class="report-amount"><fmt:formatNumber value="${refundAmount}" pattern="#,##0.##"/><small> ₫</small></div>
                <p>Các khoản đã hoàn thành công</p>
            </section>
            <section class="report-metric" aria-label="Đơn giao thành công">
                <div class="report-metric-top"><span>Đơn giao thành công</span><span class="report-icon report-icon-orders"><i class="bi bi-box-seam" aria-hidden="true"></i></span></div>
                <div class="report-amount"><fmt:formatNumber value="${revenueOrders}" pattern="#,##0"/><small> đơn</small></div>
                <p>Được ghi nhận doanh thu trong kỳ</p>
            </section>
        </div>

        <div class="report-visual-grid">
            <section class="report-panel" aria-labelledby="report-chart-heading">
                <div class="report-panel-heading"><div><h2 id="report-chart-heading">Xu hướng doanh thu</h2><p>Đối chiếu doanh thu và tiền hoàn theo thời gian</p></div>
                    <div class="report-switch" role="group" aria-label="Nhóm thời gian biểu đồ"><button type="button" data-report-group="day" aria-pressed="true" disabled>Theo ngày</button><button type="button" data-report-group="month" aria-pressed="false" disabled>Theo tháng</button></div>
                </div>
                <c:choose>
                    <c:when test="${empty revenueByDate}"><div class="report-empty"><i class="bi bi-bar-chart-line" aria-hidden="true"></i><strong>Chưa có phát sinh trong kỳ</strong><span>Thử chọn khoảng thời gian khác để xem doanh thu.</span></div></c:when>
                    <c:otherwise>
                        <div id="report-chart-shell" class="report-chart" hidden><canvas id="report-revenue-chart" role="img" aria-label="Biểu đồ doanh thu trước hoàn, tiền hoàn và doanh thu sau hoàn. Số liệu chi tiết ở bảng bên dưới."></canvas></div>
                        <p id="report-chart-fallback" class="report-chart-fallback"><i class="bi bi-info-circle" aria-hidden="true"></i> Bạn có thể xem đầy đủ số liệu trong bảng chi tiết bên dưới.</p>
                    </c:otherwise>
                </c:choose>
            </section>
            <aside class="report-panel report-reconciliation" aria-labelledby="report-reconcile-heading">
                <div class="report-panel-heading"><div><h2 id="report-reconcile-heading">Đối soát trong kỳ</h2><p>Từ doanh thu bán hàng đến sau hoàn</p></div><i class="bi bi-receipt" aria-hidden="true"></i></div>
                <div class="report-reconcile-body">
                    <div class="report-reconcile-row"><span><i class="report-marker report-marker-gross" aria-hidden="true"></i>Trước hoàn</span><strong><fmt:formatNumber value="${grossRevenue}" pattern="#,##0.##"/> ₫</strong></div>
                    <div class="report-reconcile-row"><span><i class="report-marker report-marker-refund" aria-hidden="true"></i>Tiền hoàn</span><strong class="report-refund-value">− <fmt:formatNumber value="${refundAmount}" pattern="#,##0.##"/> ₫</strong></div>
                    <div class="report-reconcile-total"><span>Sau hoàn</span><strong class="${totalRevenue lt 0 ? 'report-negative' : ''}"><fmt:formatNumber value="${totalRevenue}" pattern="#,##0.##"/> ₫</strong></div>
                    <p class="report-reconcile-note"><i class="bi bi-info-circle" aria-hidden="true"></i> Tiền hoàn trong kỳ có thể thuộc đơn đã giao từ kỳ trước.</p>
                </div>
            </aside>
        </div>

        <section class="report-panel report-detail" aria-labelledby="report-detail-heading">
            <div class="report-panel-heading"><div><h2 id="report-detail-heading">Chi tiết doanh thu theo ngày</h2><p>Ngày giao thành công và ngày xử lý hoàn tiền thành công</p></div><span class="report-badge"><i class="bi bi-table" aria-hidden="true"></i> Số liệu trong kỳ</span></div>
            <div class="report-table-wrap" role="region" aria-label="Bảng doanh thu theo ngày" tabindex="0">
                <table class="report-table" id="report-revenue-data" data-start="<c:out value='${startDate}'/>" data-end="<c:out value='${endDate}'/>">
                    <caption class="visually-hidden">Chi tiết doanh thu theo ngày, số tiền tính bằng VNĐ</caption>
                    <thead><tr><th scope="col">Ngày phát sinh</th><th scope="col" class="text-end">Đơn giao thành công</th><th scope="col" class="text-end">Trước hoàn (VNĐ)</th><th scope="col" class="text-end">Tiền hoàn (VNĐ)</th><th scope="col" class="text-end">Sau hoàn (VNĐ)</th></tr></thead>
                    <tbody>
                        <c:forEach var="row" items="${revenueByDate}"><tr data-date="<c:out value='${row[0]}'/>" data-gross="<c:out value='${row[1]}'/>" data-refund="<c:out value='${row[2]}'/>" data-net="<c:out value='${row[3]}'/>"><th scope="row"><fmt:formatDate value="${row[0]}" pattern="dd/MM/yyyy"/></th><td class="text-end"><span class="report-order-count">${row[4]}</span></td><td class="text-end"><fmt:formatNumber value="${row[1]}" pattern="#,##0.##"/></td><td class="text-end ${row[2] gt 0 ? 'report-refund-value' : 'text-muted'}"><fmt:formatNumber value="${row[2]}" pattern="#,##0.##"/></td><td class="text-end report-net-cell ${row[3] lt 0 ? 'report-negative' : ''}"><fmt:formatNumber value="${row[3]}" pattern="#,##0.##"/></td></tr></c:forEach>
                        <c:if test="${empty revenueByDate}"><tr><td colspan="5" class="report-table-empty">Không có doanh thu hoặc hoàn tiền trong kỳ đã chọn.</td></tr></c:if>
                    </tbody>
                    <tfoot><tr><th scope="row">Tổng cộng</th><td class="text-end">${revenueOrders}</td><td class="text-end"><fmt:formatNumber value="${grossRevenue}" pattern="#,##0.##"/></td><td class="text-end"><fmt:formatNumber value="${refundAmount}" pattern="#,##0.##"/></td><td class="text-end ${totalRevenue lt 0 ? 'report-negative' : ''}"><fmt:formatNumber value="${totalRevenue}" pattern="#,##0.##"/></td></tr></tfoot>
                </table>
            </div>
        </section>
        <details class="report-rules"><summary><i class="bi bi-info-circle" aria-hidden="true"></i> Cách ghi nhận số liệu</summary><div><p>Doanh thu trước hoàn tính từ đơn hoàn thành, đã thanh toán theo ngày giao thành công; đã cộng phí giao hàng và trừ giảm giá.</p><p>Tiền hoàn tính theo ngày xử lý thành công, kể cả đơn đã giao từ kỳ trước. Ngày hoặc kỳ chỉ có tiền hoàn có thể có doanh thu sau hoàn âm.</p><p>Báo cáo chưa trừ giá vốn hoặc chi phí vận hành. Excel và PDF xuất toàn bộ bảng chi tiết theo khoảng ngày đã áp dụng.</p></div></details>
        <c:if test="${not empty revenueByDate}"><script src="${pageContext.request.contextPath}/assets/vendor/chartjs/chart.umd.js" defer></script></c:if>
    </c:if>
</div>
<script src="${pageContext.request.contextPath}/assets/js/report.js?v=3" defer></script>

</div>
<%@ include file="/WEB-INF/include/footer.jsp" %>
