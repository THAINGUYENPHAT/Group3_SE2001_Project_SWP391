package dao;

/** Run with java -cp target/classes;target/test-classes dao.OrderInventoryBalanceChecks. */
public final class OrderInventoryBalanceChecks {
    public static void main(String[] args) {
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
