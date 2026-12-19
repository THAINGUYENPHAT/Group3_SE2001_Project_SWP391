package dao;

import java.math.BigDecimal;
import java.time.Instant;
import payment.PaymentGateway;
import service.OrderService;
import service.OrderWorkflowService;

/** Offline checks for checkout, VNPay timestamps, cancellation and stock balances. */
public final class OrderInventoryBalanceChecks {
    public static void main(String[] args) {
        check(OrderService.supportsAddress("123 Đường 3/2, Ninh Kiều, Cần Thơ"), "local address");
        check(OrderService.supportsAddress("123 Street, Hà Nội"), "other cities");
        check(OrderService.supportsAddress("12 Đường Trần Hưng Đạo, Cà Mau"), "free delivery nationwide");
        check(!OrderService.supportsAddress(null), "missing address");
        check(!OrderService.supportsAddress("   "), "blank address");
        check(OrderService.supportsAddress("12 Le Loi, TP. Ho Chi Minh, Viet Nam"), "unaccented address");
        check(!OrderService.supportsAddress("x"), "invalid street");
        check(!OrderService.supportsAddress("TP. Cần Thơ"), "missing street");
        check(!OrderService.supportsAddress("1 Main St, Boston, USA"), "foreign address");
        check(OrderService.validAddressInput("Tâm", "0901234567", "12 Lê Lợi, Đà Nẵng"), "delivery details");
        check(!OrderService.validAddressInput("", "0901234567", "12 Lê Lợi, Đà Nẵng"), "missing recipient");
        check(!OrderService.validAddressInput("Tâm", "12", "12 Lê Lợi, Đà Nẵng"), "invalid phone");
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
        checkPaymentTime();
        checkCancellations();
        System.out.println("Checkout, payment, cancellation and inventory checks passed.");
    }

    private static void checkPaymentTime() {
        Instant deadline = Instant.parse("2026-12-19T03:10:00Z");
        check(PaymentGateway.paymentTime("20261219100959").isBefore(deadline), "timely payment");
        check(PaymentGateway.paymentTime("20261219101000").equals(deadline), "deadline in UTC");
        check(PaymentGateway.paymentTime("20261219101001").isAfter(deadline), "late payment");
        check(PaymentGateway.paymentTime("20260230101001") == null, "invalid payment date");
        check(PaymentGateway.paymentTime(null) == null, "missing payment date");
    }

    private static void checkCancellations() {
        check(!OrderWorkflowService.requiresCancellationReview("PENDING_CONFIRMATION",
                "COD", "UNPAID", BigDecimal.TEN), "direct COD cancellation");
        check(OrderWorkflowService.requiresCancellationReview("PENDING_CONFIRMATION",
                "VNPAY", "PAID", BigDecimal.TEN), "paid order requires approval");
        check(!OrderWorkflowService.canCustomerCancel("PACKING", "VNPAY", "PAID",
                BigDecimal.TEN), "paid order already packing");
        check(!OrderWorkflowService.canCustomerCancel("SHIPPING", "COD", "UNPAID",
                BigDecimal.TEN), "shipping cannot be cancelled");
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
