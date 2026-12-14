package model;

import java.math.BigDecimal;
import java.sql.Date;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Dữ liệu tổng hợp để hiển thị/xuất báo cáo, không phải bảng DB.
public final class SalesReport {
    private BigDecimal grossRevenue = BigDecimal.ZERO;
    private BigDecimal refundAmount = BigDecimal.ZERO;
    private long revenueOrders;
    // Ngày, doanh thu trước hoàn, tiền hoàn, doanh thu sau hoàn, số đơn giao thành công.
    private final List<Object[]> revenueByDate = new ArrayList<>();

    public BigDecimal getGrossRevenue() {
        return grossRevenue;
    }

    public BigDecimal getRefundAmount() {
        return refundAmount;
    }

    public BigDecimal getRevenue() {
        return grossRevenue.subtract(refundAmount);
    }

    public long getRevenueOrders() {
        return revenueOrders;
    }

    public List<Object[]> getRevenueByDate() {
        return Collections.unmodifiableList(revenueByDate);
    }

    public void addRevenueRow(Date date, BigDecimal gross, BigDecimal refunded, long orders) {
        revenueByDate.add(new Object[]{date, gross, refunded, gross.subtract(refunded), orders});
        grossRevenue = grossRevenue.add(gross);
        refundAmount = refundAmount.add(refunded);
        revenueOrders = Math.addExact(revenueOrders, orders);
    }
}
