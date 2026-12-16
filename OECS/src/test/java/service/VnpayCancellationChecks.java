package service;

import dao.OrderWorkflowDAO;
import dao.RefundDAO;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;

/** SQL Server integration checks. Uses and removes its own isolated test database. */
public final class VnpayCancellationChecks {
    private static String url, user, password;
    private static int checks;

    public static void main(String[] args) throws Exception {
        policyChecks();
        String base = System.getenv("OECS_TEST_JDBC_URL");
        user = System.getenv("OECS_TEST_DB_USER");
        password = System.getenv("OECS_TEST_DB_PASSWORD");
        if (base == null || user == null || password == null) {
            throw new IllegalStateException("Set OECS_TEST_JDBC_URL, OECS_TEST_DB_USER and OECS_TEST_DB_PASSWORD.");
        }
        String database = "OECS_Cancel_Test_" + UUID.randomUUID().toString().replace("-", "");
        String master = base.replaceAll("(?i)databaseName=[^;]*", "databaseName=master");
        url = base.replaceAll("(?i)databaseName=[^;]*", "databaseName=" + database);
        if (master.equals(base) || !url.contains(database)) {
            throw new IllegalArgumentException("JDBC URL must include databaseName.");
        }
        try (Connection admin = DriverManager.getConnection(master, user, password)) {
            exec(admin, "CREATE DATABASE [" + database + "]");
            try {
                setup();
                integrationChecks();
                System.out.println("PASS: " + checks + " VNPay cancellation checks (isolated SQL Server database).");
            } finally {
                // Only the uniquely named disposable database created above is removed.
                exec(admin, "ALTER DATABASE [" + database + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE");
                exec(admin, "DROP DATABASE [" + database + "]");
            }
        }
    }

    private static void policyChecks() {
        check("PENDING_CONFIRMATION".equals(OrderStatusPolicy.normalize(" pending ")), "Legacy pending code");
        check("PENDING_CONFIRMATION".equals(OrderStatusPolicy.statusKey("pending confirmation")), "Display label");
        check(OrderStatusPolicy.normalize("pending confirmation") == null, "Reject labels in transitions");
        check(OrderStatusPolicy.normalize("DELIVERED") == null, "Reject legacy history status in transitions");
        check("DELIVERED".equals(OrderStatusPolicy.statusKey("delivered")), "Keep legacy history label");
        check(OrderStatusPolicy.statusKey(null).isEmpty(), "Missing display value");
        check(OrderStatusPolicy.normalize(null) == null, "Missing workflow code");
        for (String state : new String[]{"PENDING_CONFIRMATION", "CONFIRMED"}) {
            check(OrderWorkflowService.canCustomerCancel(state, "VNPAY", "PAID", BigDecimal.TEN), "Paid VNPay request " + state);
            check(OrderWorkflowService.requiresCancellationReview(state, "VNPAY", "PAID", BigDecimal.TEN), "Paid VNPay needs review " + state);
        }
        for (String state : new String[]{"PENDING_PAYMENT", "PACKING", "SHIPPING", "COMPLETED", "CANCELLED", "EXPIRED"}) {
            check(!OrderWorkflowService.canCustomerCancel(state, "VNPAY", "PAID", BigDecimal.TEN), "Paid VNPay blocked " + state);
        }
        check(OrderWorkflowService.canCustomerCancel("PENDING_CONFIRMATION", "COD", "UNPAID", BigDecimal.TEN), "COD direct cancel retained");
        check(!OrderWorkflowService.requiresCancellationReview("PENDING_CONFIRMATION", "COD", "UNPAID", BigDecimal.TEN), "COD pending no review");
        check(OrderWorkflowService.requiresCancellationReview("PACKING", "COD", "UNPAID", BigDecimal.TEN), "Existing COD packing review retained");
        check(!OrderWorkflowService.canCustomerCancel("CONFIRMED", "MOMO", "PAID", BigDecimal.TEN), "No new payment provider support");
        check(!OrderWorkflowService.canCustomerCancel(null, "VNPAY", "PAID", BigDecimal.TEN), "Unknown status blocked");
    }

    private static void setup() throws Exception {
        try (Connection c = open()) {
            String[] schema = {
                "CREATE TABLE dbo.ACCOUNT(account_id INT PRIMARY KEY, account_type VARCHAR(20), is_active BIT, deleted_at DATETIME2 NULL, locked_until DATETIME2 NULL)",
                "CREATE TABLE dbo.CUSTOMER(customer_id INT PRIMARY KEY, account_id INT)",
                "CREATE TABLE dbo.[ROLE](role_id INT PRIMARY KEY, role_name VARCHAR(20))",
                "CREATE TABLE dbo.EMPLOYEE(employee_id INT PRIMARY KEY, account_id INT, role_id INT)",
                "CREATE TABLE dbo.[ORDER](order_id INT PRIMARY KEY, customer_id INT, order_status VARCHAR(30), payment_method VARCHAR(20), payment_status VARCHAR(20), total_amount DECIMAL(18,2), stock_restored_at DATETIME2 NULL, payment_expires_at DATETIME2 NULL, cancel_request_status VARCHAR(20) NULL, cancel_request_reason NVARCHAR(500) NULL, cancel_requested_at DATETIME2 NULL, cancel_reviewed_by_employee_id INT NULL, cancel_reviewed_at DATETIME2 NULL, cancel_review_note NVARCHAR(500) NULL, cancellation_source VARCHAR(20) NULL, cancelled_at DATETIME2 NULL, delivered_at DATETIME2 NULL)",
                "CREATE TABLE dbo.PAYMENT_TRANSACTION(transaction_id BIGINT PRIMARY KEY, order_id INT, payment_method VARCHAR(20), amount DECIMAL(18,2), status VARCHAR(20), completed_at DATETIME2 NULL)",
                "CREATE TABLE dbo.PRODUCT_VARIANT(variant_id INT PRIMARY KEY, reserved_quantity INT CHECK(reserved_quantity>=0), stock_quantity INT)",
                "CREATE TABLE dbo.PRODUCT_SKU(sku_id INT PRIMARY KEY, variant_id INT)",
                "CREATE TABLE dbo.ORDER_PRODUCT(order_product_id INT IDENTITY PRIMARY KEY, order_id INT, sku_id INT, quantity INT)",
                "CREATE TABLE dbo.ORDER_STATUS_HISTORY(history_id INT IDENTITY PRIMARY KEY, order_id INT, old_status VARCHAR(30), status VARCHAR(30), actor_type VARCHAR(20), changed_by_account_id INT, reason NVARCHAR(500))",
                "CREATE TABLE dbo.NOTIFICATION(notification_id INT IDENTITY PRIMARY KEY, customer_id INT, order_id INT, title NVARCHAR(200), message NVARCHAR(1000))",
                "CREATE TABLE dbo.ORDER_CUSTOMER_POLICY(customer_id INT PRIMARY KEY, violation_count INT NOT NULL DEFAULT 0, blocked_until DATETIME2 NULL)",
                "CREATE TABLE dbo.REFUND(refund_id BIGINT IDENTITY PRIMARY KEY, order_id INT, request_product_id INT NULL, transaction_id BIGINT NOT NULL UNIQUE, refund_reason VARCHAR(30), refund_amount DECIMAL(18,2) CHECK(refund_amount>0), refund_method VARCHAR(20), refund_status VARCHAR(20), created_by_employee_id INT, processed_by_employee_id INT NULL, processed_at DATETIME2 NULL, reference_code VARCHAR(150) NULL)",
                "INSERT INTO dbo.ACCOUNT VALUES (1,'CUSTOMER',1,NULL,NULL),(2,'EMPLOYEE',1,NULL,NULL),(3,'CUSTOMER',1,NULL,NULL),(4,'EMPLOYEE',1,NULL,NULL)",
                "INSERT INTO dbo.CUSTOMER VALUES (1,1),(3,3)",
                "INSERT INTO dbo.[ROLE] VALUES (1,'STAFF'),(2,'ADMIN')",
                "INSERT INTO dbo.EMPLOYEE VALUES (20,2,1),(40,4,2)"
            };
            for (String sql : schema) exec(c, sql);
            String migration = Files.readString(Path.of("scripts/migrate-vnpay-cancellation.sql"));
            exec(c, migration);
            exec(c, migration);
            check(scalar(c, "SELECT COUNT(*) FROM sys.check_constraints WHERE name='CK_ORDER_CancelRequest'") == 1, "Migration can run twice");
        }
    }

    private static void integrationChecks() throws Exception {
        // BR-22: Admin may read, but only Staff can process orders.
        try (Connection c = open()) {
            OrderWorkflowDAO access = new OrderWorkflowDAO();
            access.requireOrderViewer(c, 4);
            access.requireOrderViewer(c, 2);
            check(access.requireStaffEmployeeId(c, 2) == 20, "Staff write access");
            expectFailure(() -> access.requireStaffEmployeeId(c, 4), "Admin is read-only");
            expectFailure(() -> access.requireOrderViewer(c, 1), "Customer cannot view staff orders");
        }
        OrderWorkflowService s = new OrderWorkflowService(VnpayCancellationChecks::open);
        for (int id : new int[]{101,102}) {
            fixture(id, id == 101 ? "PENDING_CONFIRMATION" : "CONFIRMED", "VNPAY", "PAID", true);
            check("REQUESTED".equals(s.customerCancel(1,id,"Đổi nhu cầu")), "Request accepted " + id);
            try (Connection c = open()) {
                check(scalar(c, "SELECT COUNT(*) FROM dbo.REFUND WHERE order_id="+id)==0, "No refund before approval");
                check(scalar(c, "SELECT reserved_quantity FROM dbo.PRODUCT_VARIANT WHERE variant_id="+id)==1, "Request retains stock");
            }
            check("REQUESTED".equals(s.customerCancel(1,id,"Lặp")), "Repeated request safe");
            expectFailure(() -> s.advanceOrder(2,id,id==101?"confirm":"nextStep",id==101?"PENDING_CONFIRMATION":"CONFIRMED"), "Pending request blocks fulfillment");
            expectFailure(() -> s.review(2,id,true,"Duyệt","stale-version"), "Stale review rejected");
            String version = version(id);
            check("CANCELLED".equals(s.review(2,id,true,"Đồng ý",version)), "Staff approves paid cancellation");
            assertCancelled(id);
            check("UNCHANGED".equals(s.review(2,id,true,"Lặp",version)), "Repeated approval safe");
            check("UNCHANGED".equals(s.customerCancel(1,id,"Lặp")), "Repeated cancel safe");
            assertCancelled(id);
            try (Connection c = open()) {
                c.setAutoCommit(false);
                RefundDAO.createOrderCancellationRefunds(c,id,20);
                c.commit();
            }
            assertCancelled(id);
        }
        fixture(103,"CONFIRMED","VNPAY","PAID",true);
        expectFailure(() -> s.customerCancel(3,103,"Sai chủ"), "Ownership checked");
        expectFailure(() -> s.customerCancel(1,103," "), "Review reason required");
        s.customerCancel(1,103,"Không mua nữa");
        expectFailure(() -> s.review(3,103,true,"Duyệt",version(103)), "Staff permission checked");
        check("REJECTED".equals(s.review(2,103,false,"Đơn vẫn cần giao",version(103))), "Reject request");
        try (Connection c=open()) {
            check(scalar(c,"SELECT COUNT(*) FROM dbo.[ORDER] WHERE order_id=103 AND order_status='CONFIRMED' AND payment_status='PAID' AND cancel_request_status='REJECTED'")==1,"Rejection preserves paid order");
            check(scalar(c,"SELECT reserved_quantity FROM dbo.PRODUCT_VARIANT WHERE variant_id=103")==1,"Rejection retains stock");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.REFUND WHERE order_id=103")==0,"Rejection creates no refund");
        }
        check("REQUESTED".equals(s.customerCancel(1,103,"Gửi lại")), "Can re-request after rejection");
        for (String state : new String[]{"PACKING","SHIPPING","COMPLETED"}) {
            int id=110+state.length();
            fixture(id,state,"VNPAY","PAID",true);
            expectFailure(() -> s.customerCancel(1,id,"Trang cũ"), "Server blocks paid " + state);
        }
        fixture(121,"PENDING_CONFIRMATION","VNPAY","PAID",false);
        s.customerCancel(1,121,"Hủy");
        expectFailure(() -> s.review(2,121,true,"Duyệt",version(121)),"Missing successful payment rolls back");
        assertPending(121);

        fixture(122,"CONFIRMED","VNPAY","PAID",true);
        s.customerCancel(1,122,"Hủy");
        try(Connection c=open()) {exec(c,"CREATE TRIGGER dbo.fail_refund ON dbo.REFUND AFTER INSERT AS THROW 50002, 'Injected refund failure', 1;");}
        try {expectFailure(() -> s.review(2,122,true,"Duyệt",version(122)),"Refund failure rolls back cancellation");}
        finally {try(Connection c=open()){exec(c,"DROP TRIGGER dbo.fail_refund");}}
        assertPending(122);
        check("CANCELLED".equals(s.review(2,122,true,"Thử lại",version(122))),"Retry after rollback");
        assertCancelled(122);

        fixture(123,"PENDING_CONFIRMATION","COD","UNPAID",false);
        check("CANCELLED".equals(s.customerCancel(1,123,null)),"COD direct cancellation retained");
        try(Connection c=open()){check(scalar(c,"SELECT COUNT(*) FROM dbo.REFUND WHERE order_id=123")==0,"Unpaid cancellation creates no refund");}
        fixture(124,"PENDING_CONFIRMATION","VNPAY","PAID",true);
        check("CANCELLED".equals(s.staffCancel(2,124,"Khách liên hệ cửa hàng")),"Staff can cancel paid order directly");
        assertCancelled(124);

        fixture(125,"PENDING_CONFIRMATION","VNPAY","PAID",true);
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            Future<String> a=pool.submit(()->s.customerCancel(1,125,"Yêu cầu A"));
            Future<String> b=pool.submit(()->s.customerCancel(1,125,"Yêu cầu B"));
            check("REQUESTED".equals(a.get(30,TimeUnit.SECONDS))&&"REQUESTED".equals(b.get(30,TimeUnit.SECONDS)),"Concurrent requests serialized");
            String v=version(125);
            Future<String> x=pool.submit(()->s.review(2,125,true,"Duyệt A",v));
            Future<String> y=pool.submit(()->s.review(2,125,true,"Duyệt B",v));
            String first=x.get(30,TimeUnit.SECONDS),second=y.get(30,TimeUnit.SECONDS);
            check(("CANCELLED".equals(first)&&"UNCHANGED".equals(second))||("UNCHANGED".equals(first)&&"CANCELLED".equals(second)),"Concurrent approvals settle once");
            assertCancelled(125);
        } finally {pool.shutdownNow();}
    }

    private static void fixture(int id,String state,String method,String paid,boolean payment) throws Exception {
        try(Connection c=open()) {
            exec(c,"INSERT INTO dbo.[ORDER](order_id,customer_id,order_status,payment_method,payment_status,total_amount) VALUES ("+id+",1,'"+state+"','"+method+"','"+paid+"',100000)");
            exec(c,"INSERT INTO dbo.PRODUCT_VARIANT VALUES ("+id+",1,10)");
            exec(c,"INSERT INTO dbo.PRODUCT_SKU VALUES ("+id+","+id+")");
            exec(c,"INSERT INTO dbo.ORDER_PRODUCT(order_id,sku_id,quantity) VALUES ("+id+","+id+",1)");
            if(payment) exec(c,"INSERT INTO dbo.PAYMENT_TRANSACTION VALUES ("+id+","+id+",'VNPAY',100000,'SUCCESS',SYSUTCDATETIME())");
        }
    }
    private static void assertCancelled(int id) throws Exception {
        try(Connection c=open()) {
            check(scalar(c,"SELECT COUNT(*) FROM dbo.[ORDER] WHERE order_id="+id+" AND order_status='CANCELLED' AND payment_status='PAID'")==1,"Cancelled order retains payment evidence");
            check(scalar(c,"SELECT reserved_quantity FROM dbo.PRODUCT_VARIANT WHERE variant_id="+id)==0,"Reservation released once");
            check(scalar(c,"SELECT stock_quantity FROM dbo.PRODUCT_VARIANT WHERE variant_id="+id)==10,"No physical inventory change");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.REFUND WHERE order_id="+id+" AND transaction_id="+id+" AND refund_reason='ORDER_CANCELLED' AND refund_method='VNPAY' AND refund_status='PENDING' AND refund_amount=100000 AND created_by_employee_id=20")==1,"One linked pending refund visible in refund management");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.ORDER_STATUS_HISTORY WHERE order_id="+id+" AND status='CANCELLED'")==1,"One cancellation history event");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.NOTIFICATION WHERE order_id="+id)==1,"One customer notification");
        }
    }
    private static void assertPending(int id) throws Exception {
        try(Connection c=open()) {
            check(scalar(c,"SELECT COUNT(*) FROM dbo.[ORDER] WHERE order_id="+id+" AND cancel_request_status='PENDING' AND order_status<>'CANCELLED'")==1,"Failed approval preserves pending request");
            check(scalar(c,"SELECT reserved_quantity FROM dbo.PRODUCT_VARIANT WHERE variant_id="+id)==1,"Failed approval retains stock");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.REFUND WHERE order_id="+id)==0,"Failed approval leaves no refund");
            check(scalar(c,"SELECT COUNT(*) FROM dbo.ORDER_STATUS_HISTORY WHERE order_id="+id+" AND status='CANCELLED'")==0,"Failed approval leaves no cancellation history");
        }
    }
    private static String version(int id) throws Exception {
        try(Connection c=open();Statement st=c.createStatement();ResultSet rs=st.executeQuery("SELECT CONVERT(VARCHAR(33),cancel_requested_at,126) FROM dbo.[ORDER] WHERE order_id="+id)) {rs.next();return rs.getString(1);}
    }
    private static Connection open() throws SQLException {return DriverManager.getConnection(url,user,password);}
    private static void exec(Connection c,String sql) throws SQLException {try(Statement s=c.createStatement()){s.execute(sql);}}
    private static long scalar(Connection c,String sql) throws SQLException {try(Statement s=c.createStatement();ResultSet rs=s.executeQuery(sql)){rs.next();return rs.getLong(1);}}
    private static void check(boolean ok,String message) {if(!ok)throw new AssertionError(message);checks++;}
    private interface Task {void run() throws Exception;}
    private static void expectFailure(Task task,String message) throws Exception {try{task.run();}catch(IllegalArgumentException|IllegalStateException|SQLException expected){checks++;return;}throw new AssertionError(message);}
}
