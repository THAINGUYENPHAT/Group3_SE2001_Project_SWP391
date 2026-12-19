package dao;

/** Run with java -cp target/classes;target/test-classes dao.OrderInventoryBalanceChecks. */
public final class OrderInventoryBalanceChecks {
    public static void main(String[] args) {
        check(service.OrderService.supportsAddress("123 Đường 3/2, Ninh Kiều, Cần Thơ"), "Cần Thơ address");
        check(service.OrderService.supportsAddress("123 Street, TP. Can Tho, Viet Nam"), "unaccented address");
        check(!service.OrderService.supportsAddress("123 Street, Hà Nội"), "unsupported city");
        check(!service.OrderService.supportsAddress("Cần Thơ Street, Hà Nội"), "city must be last");
        check(!service.OrderService.supportsAddress(null), "missing address");
        check(service.OrderService.calculateShippingFee(java.math.BigDecimal.ONE).signum() == 0, "free shipping");
        check(OrderInventoryDAO.balance("OUT", 1, 0, 1) == 0, "last unit");
        check(OrderInventoryDAO.balance("IN", 3, 1, 2) == 5, "restore");
        rejects(() -> OrderInventoryDAO.balance("OUT", 1, 0, 2));
        rejects(() -> OrderInventoryDAO.balance("OUT", 2, 1, 2));
        rejects(() -> OrderInventoryDAO.balance("IN", Integer.MAX_VALUE, 0, 1));
        rejects(() -> OrderInventoryDAO.balance("RESERVE", 2, 0, 1));
        rejects(() -> OrderInventoryDAO.balance("OUT", 2, 0, 0));
        System.out.println("Order inventory balance checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejects(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid balance to be rejected");
    }
}
