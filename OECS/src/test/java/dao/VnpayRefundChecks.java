package dao;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.*;

/** Run dao.VnpayRefundChecks with the application's SQL Server JDBC driver.
 * Only session-local temp tables are written. No VNPay endpoint is called.
 */
public final class VnpayRefundChecks extends RefundDAO {
    private Connection session;
    private int passed;

    public static void main(String[] args) {
        try {
            new VnpayRefundChecks().runChecks();
        } catch (SQLException ex) {
            throw new AssertionError(ex);
        }
    }

    // DAOs close each connection. Share one SQL session to retain #tables across transactions.
    @Override public Connection getConnection() {
        return session;
    }

    private Connection isolated(Connection db) {
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "prepareStatement":
                    String sql = ((String)args[0]).replace("dbo.[ORDER]", "#ORDER")
                            .replace("dbo.[ROLE]", "#ROLE").replace("dbo.", "#");
                    if (!sql.contains("#") || sql.contains("dbo.")) throw new AssertionError(sql);
                    return db.prepareStatement(sql);
                case "close": return null;
                case "isClosed": return db.isClosed();
                case "getAutoCommit": return db.getAutoCommit();
                case "setAutoCommit": db.setAutoCommit((boolean)args[0]); return null;
                case "commit": db.commit(); return null;
                case "rollback": db.rollback(); return null;
                default: throw new UnsupportedOperationException(method.getName());
            }
        });
    }

    private static void fixtures(Statement s) throws SQLException {
        s.execute("CREATE TABLE #ORDER(order_id int, customer_id int, total_amount decimal(18,2), "
                + "discount_amount int, shipping_fee int, payment_method varchar(20), payment_status varchar(20), order_status varchar(20));"
                + "INSERT #ORDER VALUES (1,8,310000,10000,20000,'VNPAY','PAID','COMPLETED'),"
                + "(2,8,50000,0,0,'VNPAY','PAID','CANCELLED'),(3,8,50000,0,0,'VNPAY','UNPAID','EXPIRED');"
                + "CREATE TABLE #PAYMENT_TRANSACTION(transaction_id bigint,order_id int,amount int,status varchar(20),payment_method varchar(20));"
                + "INSERT #PAYMENT_TRANSACTION VALUES (11,1,310000,'SUCCESS','VNPAY'),(22,2,50000,'SUCCESS','VNPAY'),"
                + "(33,3,50000,'SUCCESS','VNPAY'),(44,3,50000,'FAILED','VNPAY');"
                + "CREATE TABLE #EMPLOYEE(employee_id int,account_id int,role_id int,email varchar(40),username varchar(30));"
                + "INSERT #EMPLOYEE VALUES (7,91,2,'staff@example.test','staff');"
                + "SELECT *, 'EMPLOYEE' account_type,1 is_active,CAST(NULL AS datetime2) deleted_at,"
                + "CAST(NULL AS datetime2) locked_until INTO #IDENTITY_DIRECTORY FROM #EMPLOYEE;"
                + "SELECT 2 role_id,'STAFF' role_name INTO #ROLE;"
                + "SELECT 5 request_id,1 order_id,'APPROVED' request_status INTO #RETURN_REQUEST;"
                + "CREATE TABLE #ORDER_PRODUCT(order_product_id int IDENTITY,order_id int,sku_id int,quantity int,price int);"
                + "INSERT #ORDER_PRODUCT VALUES(1,101,1,100000),(1,102,1,200000);"
                + "CREATE TABLE #RETURN_REQUEST_PRODUCT(request_id int,request_product_id int,sku_id int,quantity int);"
                + "INSERT #RETURN_REQUEST_PRODUCT VALUES(5,51,101,1),(5,52,102,1);"
                + "CREATE TABLE #RETURN_REQUEST_HISTORY(history_id int IDENTITY,request_product_id int,status varchar(30),"
                + "updated_by_employee_id int,note nvarchar(1000),delivery_event varchar(20),updated_at datetime2 DEFAULT SYSDATETIME());"
                + "INSERT #RETURN_REQUEST_HISTORY(request_product_id,status) VALUES (51,'REFUND_PENDING'),(52,'QC_FAILED');");
        s.execute("SELECT TOP (0) * INTO #REFUND FROM dbo.REFUND;"
                + "ALTER TABLE #REFUND ADD DEFAULT SYSUTCDATETIME() FOR created_at;"
                + "CREATE UNIQUE INDEX ux_product ON #REFUND(request_product_id) WHERE request_product_id IS NOT NULL;"
                + "CREATE UNIQUE INDEX ux_payment ON #REFUND(transaction_id) WHERE request_product_id IS NULL AND transaction_id IS NOT NULL;"
                + "CREATE UNIQUE INDEX ux_ref ON #REFUND(refund_method,reference_code) WHERE reference_code IS NOT NULL;"
                + "CREATE TABLE #NOTIFICATION(customer_id int,order_id int,title nvarchar(200),message nvarchar(1000));"
                + "CREATE TABLE #AUDIT_LOG(actor_account_id int,actor_identifier varchar(150),action varchar(50),"
                + "entity_type varchar(50),entity_id bigint,description nvarchar(500),ip_address varchar(45));");
    }

    private void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
        System.out.println("PASS " + (++passed) + " " + name);
    }

    private interface Operation { void run() throws SQLException; }

    private void reject(String name, String expected, Operation op) throws SQLException {
        try {
            op.run();
            throw new AssertionError("Unexpected acceptance: " + name);
        } catch (IllegalArgumentException ex) {
            if (!ex.getMessage().contains(expected)) throw ex;
            check(true, name);
        }
    }

    private static long value(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) {
            if (!rs.next()) throw new AssertionError(sql);
            return rs.getLong(1);
        }
    }

    private boolean confirm(long id, String from, String ref) throws SQLException {
        return updateRefundStatus(id, from, "SUCCESS", 7, ref, "", "127.0.0.1");
    }

    private void runChecks() throws SQLException {
        try (Connection db = super.getConnection(); Statement s = db.createStatement()) {
            fixtures(s);
            session = isolated(db);
            ReturnExchangeDAO returns = new ReturnExchangeDAO(() -> session);
            Operation first = () -> returns.processRefund(5,51,91,"createRefund","","");
            Operation second = () -> returns.processRefund(5,52,91,"createRefund","","");
            reject("QC failed", "chưa đạt QC", second);
            s.execute("UPDATE #PAYMENT_TRANSACTION SET amount=1 WHERE transaction_id=11");
            reject("wrong captured amount", "giao dịch thanh toán gốc", first);
            s.execute("UPDATE #PAYMENT_TRANSACTION SET amount=310000 WHERE transaction_id=11;"
                    + "INSERT #PAYMENT_TRANSACTION VALUES(12,1,310000,'SUCCESS','VNPAY')");
            reject("duplicate successful charge", "nhiều giao dịch", first);
            s.execute("UPDATE #PAYMENT_TRANSACTION SET status='FAILED' WHERE transaction_id=12");
            first.run();
            long id = value(s,"SELECT refund_id FROM #REFUND WHERE request_product_id=51 AND transaction_id=11 AND refund_amount=96667");
            check(id>0,"first SKU, voucher applied");
            reject("same SKU twice", "đã có bản ghi Refund", first);
            s.execute("INSERT #RETURN_REQUEST_HISTORY(request_product_id,status) VALUES (52,'REFUND_PENDING')");
            second.run();
            long other = value(s,"SELECT refund_id FROM #REFUND WHERE request_product_id=52 AND transaction_id=11 AND refund_amount=213333");
            check(other!=id && value(s,"SELECT SUM(refund_amount) FROM #REFUND WHERE order_id=1")==310000,
                    "two SKUs share one payment; shipping refunded once");
            reject("missing reference", "mã giao dịch", () -> confirm(id,"PENDING",""));
            reject("missing failure reason", "lý do", () -> updateRefundStatus(id,"PENDING","FAILED",7,"","",""));
            check(updateRefundStatus(id,"PENDING","FAILED",7,"","Bank declined","127.0.0.1")
                    && value(s,"SELECT COUNT(*) FROM #RETURN_REQUEST_HISTORY WHERE status='REFUND_FAILED'")==1,"failed and history");
            check(confirm(id,"FAILED","TEST-1"),"retry failed transfer");
            reject("stale status", "đã thay đổi", () -> confirm(id,"PENDING","TEST-2"));
            try {
                confirm(other,"PENDING","TEST-1");
                throw new AssertionError("duplicate reference accepted");
            } catch(SQLException ex) {
                if(ex.getErrorCode()!=2601 && ex.getErrorCode()!=2627) throw ex;
                check("PENDING".equals(getRefundById(other).getRefundStatus()),"duplicate reference rollback");
            }
            check(confirm(other,"PENDING","TEST-2") && value(s,"SELECT COUNT(*) FROM #RETURN_REQUEST_HISTORY WHERE status='REFUND_DONE'")==2,
                    "second transfer and history");
            BigDecimal amount = BigDecimal.valueOf(50000);
            db.setAutoCommit(false);
            check(createOrderCancellationRefund(session,2,22,amount,7)
                    && !createOrderCancellationRefund(session,2,22,amount,7),"cancelled order, idempotent");
            reject("failed original payment", "giao dịch", () -> createPaymentExceptionRefund(session,3,44,amount));
            reject("overpayment limit", "vượt", () -> createPaymentExceptionRefund(session,3,33,amount.add(BigDecimal.ONE)));
            check(createPaymentExceptionRefund(session,3,33,amount),"late payment on expired order");
            db.commit();
            long cancelled=value(s,"SELECT refund_id FROM #REFUND WHERE order_id=2");
            long late=value(s,"SELECT refund_id FROM #REFUND WHERE order_id=3");
            check(confirm(cancelled,"PENDING","TEST-3") && confirm(late,"PENDING","TEST-4"),"confirm cancellation and exception");
            check(value(s,"SELECT COUNT(*) FROM #NOTIFICATION")==5
                    && value(s,"SELECT COUNT(*) FROM #AUDIT_LOG WHERE action='UPDATE_REFUND_STATUS'")==5
                    && value(s,"SELECT COUNT(*) FROM #AUDIT_LOG WHERE action='CREATE_REFUND'")==4
                    && value(s,"SELECT COUNT(*) FROM #AUDIT_LOG WHERE actor_identifier='SYSTEM' AND actor_account_id IS NULL")==1,
                    "notifications, staff and system audits");
        }
    }
}
