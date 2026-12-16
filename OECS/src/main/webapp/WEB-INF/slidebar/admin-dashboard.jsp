<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<fmt:setLocale value="vi_VN"/>
<c:url var="dashboardReportUrl" value="/admin/report"><c:param name="startDate" value="${startDate}"/><c:param name="endDate" value="${endDate}"/></c:url>
<div class="dashboard-heading">
    <div><h1>Admin Dashboard</h1><p class="dashboard-subtitle">Tổng quan kinh doanh và quản trị</p></div>
    <form class="dashboard-filter" method="get" action="${pageContext.request.contextPath}/admin/dashboard">
        <div><label for="startDate">Từ ngày</label><input class="form-control form-control-sm" type="date" id="startDate" name="startDate" value="<c:out value='${startDate}'/>" required></div>
        <div><label for="endDate">Đến ngày</label><input class="form-control form-control-sm" type="date" id="endDate" name="endDate" value="<c:out value='${endDate}'/>" required></div>
        <div><label for="groupBy">Biểu đồ</label><select class="form-select form-select-sm" id="groupBy" name="groupBy"><option value="day" ${groupBy eq 'day' ? 'selected' : ''}>Theo ngày</option><option value="month" ${groupBy eq 'month' ? 'selected' : ''}>Theo tháng</option></select></div>
        <button class="btn btn-primary btn-sm" type="submit">Lọc</button>
        <a class="btn btn-outline-secondary btn-sm" href="${pageContext.request.contextPath}/admin/dashboard">Đặt lại</a>
    </form>
</div>
<c:if test="${not empty dateError}"><div class="alert alert-warning"><c:out value="${dateError}"/> Đang hiển thị 30 ngày gần nhất.</div></c:if>
<a class="refund-summary" href="${pageContext.request.contextPath}/staff/refunds"><span><i class="bi bi-cash-coin me-2" aria-hidden="true"></i><strong><fmt:formatNumber value="${refundCaseCount}"/></strong> đơn cần đối soát hoàn tiền</span><span>Xem danh sách <i class="bi bi-arrow-right ms-1" aria-hidden="true"></i></span></a>
<div class="dashboard-kpis">
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-cash-stack" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Tổng doanh thu</div><div class="dashboard-kpi-value money"><fmt:formatNumber value="${totalRevenue}" pattern="#,##0"/> đ</div><div class="dashboard-kpi-small">Giao thành công trong kỳ, trừ tiền hoàn thành công trong kỳ</div></div></div>
    <a class="dashboard-kpi" href="${pageContext.request.contextPath}/admin/orders" aria-label="Quản lý đơn hàng: xem danh sách"><span class="dashboard-kpi-icon"><i class="bi bi-cart3" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Tổng đơn hàng</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${totalOrders}"/></div><div class="dashboard-kpi-small">Đơn được tạo trong kỳ</div></div></a>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-check-circle" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đơn hoàn thành</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${completedOrders}"/></div><div class="dashboard-kpi-small">Trong khoảng ngày đã chọn</div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon warning"><i class="bi bi-x-circle" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đơn đã hủy</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${cancelledOrders}"/></div><div class="dashboard-kpi-small">Trong khoảng ngày đã chọn</div></div></div>
</div>
<div class="dashboard-kpis">
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-clock" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Đơn đang xử lý</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${processingOrders}"/></div><div class="dashboard-kpi-small">Chờ xác nhận, xác nhận và đóng gói hiện tại</div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-boxes" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Tồn kho thực tế</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${totalStock}"/></div><div class="dashboard-kpi-small">Trong đó có <fmt:formatNumber value="${defectiveStock}"/> hàng lỗi</div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-bookmark-check" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Hàng giữ chỗ</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${reservedStock}"/></div><div class="dashboard-kpi-small">Đã dành cho các đơn hàng</div></div></div>
    <div class="dashboard-kpi"><span class="dashboard-kpi-icon"><i class="bi bi-box-seam" aria-hidden="true"></i></span><div><div class="dashboard-kpi-label">Hàng khả dụng</div><div class="dashboard-kpi-value"><fmt:formatNumber value="${sellableStock}"/></div><div class="dashboard-kpi-small">Tồn thực tế trừ giữ chỗ và hàng lỗi</div></div></div>
</div>
<section class="dashboard-panel" aria-labelledby="revenue-heading">
    <div class="dashboard-panel-heading"><div><h2 id="revenue-heading">Doanh thu theo ${groupBy eq 'month' ? 'tháng' : 'ngày'}</h2><div class="small text-muted mt-1">Theo ngày giao thành công và ngày hoàn tiền · VNĐ</div></div><a class="btn btn-outline-primary btn-sm" href="<c:out value='${dashboardReportUrl}'/>">Báo cáo</a></div>
    <c:choose>
        <c:when test="${empty revenueByDate}"><p class="text-muted text-center py-5 mb-0">Không có doanh thu hoặc hoàn tiền trong kỳ.</p></c:when>
        <c:otherwise>
            <div id="dashboard-chart-area" class="dashboard-chart"><canvas id="dashboard-revenue-chart" role="img" aria-label="Biểu đồ doanh thu theo khoảng ngày đã chọn"></canvas></div>
            <div id="dashboard-chart-fallback" class="dashboard-panel-body table-responsive">
                <table class="dashboard-table" id="dashboard-revenue-data" data-group="<c:out value='${groupBy}'/>" data-start="<c:out value='${startDate}'/>" data-end="<c:out value='${endDate}'/>">
                    <caption class="visually-hidden">Số liệu doanh thu dùng cho biểu đồ</caption><thead><tr><th>Thời gian</th><th class="text-end">Doanh thu</th></tr></thead><tbody>
                    <c:forEach var="row" items="${revenueByDate}"><tr data-period="<c:out value='${row[0]}'/>" data-amount="<c:out value='${row[1]}'/>"><td><c:out value="${row[0]}"/></td><td class="money text-end"><fmt:formatNumber value="${row[1]}" pattern="#,##0"/> đ</td></tr></c:forEach>
                    </tbody>
                </table>
            </div>
        </c:otherwise>
    </c:choose>
</section>
<div class="dashboard-bottom-grid">
    <section class="dashboard-panel" aria-labelledby="top-products-heading">
        <div class="dashboard-panel-heading"><h2 id="top-products-heading">Sản phẩm bán chạy</h2><i class="bi bi-trophy text-primary" aria-hidden="true"></i></div>
        <div class="dashboard-panel-body table-responsive">
            <table class="dashboard-table"><thead><tr><th>Sản phẩm</th><th class="text-end">Số lượng bán</th></tr></thead><tbody>
            <c:forEach var="product" items="${topSellingProducts}"><tr><td><div class="dashboard-product"><c:if test="${not empty product[1]}"><c:url var="dashboardProductImage" value="/${product[1]}"/><img src="<c:out value='${dashboardProductImage}'/>" alt="" loading="lazy"></c:if><c:out value="${product[0]}"/></div></td><td class="text-end"><fmt:formatNumber value="${product[3]}"/></td></tr></c:forEach>
            <c:if test="${empty topSellingProducts}"><tr><td colspan="2" class="dashboard-empty">Chưa có sản phẩm bán trong kỳ.</td></tr></c:if>
            </tbody></table>
            <p class="small text-muted mt-3 mb-0">Top 5 từ đơn hoàn thành đã thanh toán trong kỳ; đã trừ số lượng trả hàng được hoàn tiền thành công.</p>
        </div>
    </section>
    <section class="dashboard-panel" aria-labelledby="low-stock-heading">
        <div class="dashboard-panel-heading"><h2 id="low-stock-heading">Biến thể tồn kho thấp</h2></div>
        <div class="dashboard-panel-body dashboard-scroll table-responsive">
            <table class="dashboard-table"><thead><tr><th>Sản phẩm / Biến thể</th><th class="text-end">Khả dụng</th><th>Trạng thái</th></tr></thead><tbody>
            <c:forEach var="variant" items="${lowStockProducts}" end="9"><tr><td><c:out value="${variant[1]}"/><div class="small text-muted"><c:out value="${variant[0]}"/></div></td><td class="text-end"><fmt:formatNumber value="${variant[3]}"/></td><td><span class="dashboard-pill ${variant[3] le 0 ? 'warning' : 'low'}">${variant[3] le 0 ? 'Hết hàng' : 'Sắp hết'}</span></td></tr></c:forEach>
            <c:if test="${empty lowStockProducts}"><tr><td colspan="3" class="dashboard-empty">Không có biến thể tồn kho thấp.</td></tr></c:if>
            </tbody></table>
            <p class="small text-muted mt-3 mb-0">Tồn khả dụng hiện tại, không áp dụng bộ lọc ngày. Hiển thị tối đa 10 biến thể.</p>
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/assets/vendor/chartjs/chart.umd.js"></script>
<script src="${pageContext.request.contextPath}/assets/slidebar/js/admin-dashboard.js?v=2"></script>
<%@include file="/WEB-INF/include/footer.jsp"%>
