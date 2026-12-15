package service;

import java.util.Locale;
import java.util.Set;

public final class OrderStatusPolicy {

    private static final Set<String> VALID_STATUSES = Set.of(
            "PENDING_PAYMENT", "PENDING_CONFIRMATION",
            "CONFIRMED", "PACKING", "SHIPPING",
            "COMPLETED", "CANCELLED", "EXPIRED", "RETURNED"
    );

    private OrderStatusPolicy() {
    }

    public static String normalize(String status) {
        if (status == null) {
            return null;
        }

        String value = status.trim().toUpperCase(Locale.ROOT);

        // Keep the legacy PENDING alias for older orders.
        if ("PENDING".equals(value)) {
            return "PENDING_CONFIRMATION";
        }

        return VALID_STATUSES.contains(value) ? value : null;
    }

    /**
     * BR-14: Return the next fulfillment status in the required sequence.
     * Return null if staff cannot advance the order through this workflow.
     */
    public static String nextStatus(String currentStatus) {
        String current = normalize(currentStatus);

        if (current == null) {
            return null;
        }

        switch (current) {
            case "PENDING_CONFIRMATION":
                return "CONFIRMED";

            case "CONFIRMED":
                return "PACKING";

            case "PACKING":
                return "SHIPPING";

            case "SHIPPING":
                return "COMPLETED";

            default:
                return null;
        }
    }

    /**
     * UC-16.3 / UC-16.4: Require explicit approval before fulfillment.
     * Reject actions that do not match the current order status.
     */
    public static String requestedStatus(String currentStatus, String action) {
        String next = nextStatus(currentStatus);

        if (next == null) {
            return null;
        }

        String expectedAction = "CONFIRMED".equals(next)
                ? "confirm"
                : "nextStep";

        if (!expectedAction.equals(action)) {
            return null;
        }

        return next;
    }
}