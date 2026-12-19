package dao;

import java.math.BigDecimal;
import service.OrderService;

/** Offline checks for checkout totals, delivery addresses and stock balances. */
public final class OrderInventoryBalanceChecks {
    public static void main(String[] args) {
        check(OrderService.supportsAddress("123 Đường 3/2, Ninh Kiều, Cần Thơ"), "local address");
        check(OrderService.supportsAddress("123 Street, Hà Nội"), "other cities");
        check(OrderService.supportsAddress("12 Đường Trần Hưng Đạo, Cà Mau"), "free delivery nationwide");
        check(!OrderService.supportsAddress(null), "missing address");
        check(!OrderService.supportsAddress("   "), "blank address");
        check(OrderService.calculateTotalAmount(new BigDecimal("200000"), BigDecimal.ZERO)
                .compareTo(new BigDecimal("200000")) == 0, "no fee on small orders");
        check(OrderService.calculateTotalAmount(new BigDecimal("6000000"), new BigDecimal("50000"))
                .compareTo(new BigDecimal("5950000")) == 0, "discount only");
        check(OrderService.calculateTotalAmount(BigDecimal.ONE, BigDecimal.TEN).signum() == 0, "zero floor");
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
