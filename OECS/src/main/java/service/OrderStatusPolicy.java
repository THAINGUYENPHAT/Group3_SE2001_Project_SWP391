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

    // Older orders use PENDING for PENDING_CONFIRMATION.
    private static String canonicalCode(String status) {
        String code = status.trim().toUpperCase(Locale.ROOT);
        return "PENDING".equals(code) ? "PENDING_CONFIRMATION" : code;
    }

    /** Preserve legacy labels in history without making them valid transitions. */
    public static String statusKey(String status) {
        return status == null ? "" : canonicalCode(status).replace(' ', '_');
    }

    /** BR-14: Accept only known workflow codes for a status transition. */
    public static String normalize(String status) {
        if (status == null) {
            return null;
        }
        String code = canonicalCode(status);
        return VALID_STATUSES.contains(code) ? code : null;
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