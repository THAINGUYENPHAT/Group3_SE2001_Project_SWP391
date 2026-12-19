package dao;

import db.DBContext;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import model.SalesReport;

/** Integration checks using session-local tables only. */
public final class RevenueAndSkuConditionChecks {
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        System.out.println("PASS " + label);
    }
    private static Connection isolated(Connection db) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    if (method.getName().equals("prepareStatement")) {
                        String sql = ((String) args[0]).replace("dbo.[ORDER]", "#ORDER").replace("dbo.", "#");
                        if (sql.contains("dbo.") || !sql.contains("#")) throw new AssertionError(sql);
                        return db.prepareStatement(sql);
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }
    private static int value(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) { rs.next(); return rs.getInt(1); }
    }
    public static void main(String[] args) throws Exception {
        try (Connection db = new DBContext().getConnection(); Statement s = db.createStatement()) {
            s.execute("CREATE TABLE #ORDER(order_id int,order_status varchar(20),payment_status varchar(20),delivered_at datetime2,total_amount decimal(18,2),stock_restored_at datetime2);"
                    + "INSERT #ORDER VALUES (1,'COMPLETED','PAID','2026-12-01',100,NULL),(2,'CANCELLED','PAID',NULL,50,NULL),"
                    + "(3,'COMPLETED','PAID','2026-12-02',100,NULL);"
                    + "CREATE TABLE #REFUND(order_id int,refund_reason varchar(30),refund_status varchar(20),refund_amount decimal(18,2),processed_at datetime2);"
                    + "INSERT #REFUND VALUES (1,'RETURN','SUCCESS',30,'2026-12-02'),(2,'ORDER_CANCELLED','SUCCESS',50,'2026-12-02'),"
                    + "(1,'PAYMENT_EXCEPTION','SUCCESS',70,'2026-12-02'),(3,'RETURN','PENDING',10,'2026-12-02');"
                    + "CREATE TABLE #PRODUCT_SKU(sku_id int,variant_id int,sku_code varchar(100),is_active bit,is_defective bit);"
                    + "INSERT #PRODUCT_SKU VALUES (1,10,'A',1,0),(2,10,'B',1,1),(3,10,'C',1,0);"
                    + "CREATE TABLE #ORDER_PRODUCT(order_id int,sku_id int,sku_code_snapshot varchar(100));"
                    + "INSERT #ORDER_PRODUCT VALUES (1,3,'C');"
                    + "CREATE TABLE #RETURN_REQUEST(request_id int,order_id int);"
                    + "CREATE TABLE #RETURN_REQUEST_PRODUCT(request_product_id int,request_id int,sku_id int);"
                    + "CREATE TABLE #INVENTORY_MOVEMENT(movement_type varchar(30),note nvarchar(500));");
            Connection c = isolated(db);
            SalesReport report = ReportDAO.loadRevenue(c, LocalDate.of(2026,12,1), LocalDate.of(2026,12,4));
            check(report.getRefundAmount().compareTo(new BigDecimal("30")) == 0, "Only completed-order returns reduce revenue");
            check(report.getRevenueOrders() == 2, "Completed paid orders counted");
            db.setAutoCommit(false);
            try {
                SkuConditionDAO.markInspected(c, 1, 10, true);
                check(value(s, "SELECT CAST(is_defective AS int) FROM #PRODUCT_SKU WHERE sku_id=1") == 1, "Inspection marks exact SKU");
                SkuConditionDAO.adjust(c, 10, "RESTORE_DEFECTIVE", 1, "A");
                check(value(s, "SELECT CAST(is_defective AS int) FROM #PRODUCT_SKU WHERE sku_id=1") == 0, "Restore clears defect");
                SkuConditionDAO.adjust(c, 10, "SUPPLIER_RETURN", 1, "B");
                check(value(s, "SELECT CAST(is_active AS int) FROM #PRODUCT_SKU WHERE sku_id=2") == 0, "Supplier return deactivates SKU");
                try {
                    SkuConditionDAO.adjust(c, 10, "MARK_DEFECTIVE", 1, "C");
                    throw new AssertionError("Sold SKU accepted");
                } catch (IllegalArgumentException expected) { check(true, "Sold SKU rejected"); }
            } finally { db.rollback(); db.setAutoCommit(true); }
        }
    }
}
