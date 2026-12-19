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

    /** UC-16.3: Accept only known workflow codes for a status transition. */
    public static String normalize(String status) {
        String normalized = null;
        if (status != null) {
            String code = canonicalCode(status);
            if (VALID_STATUSES.contains(code)) {
                normalized = code;
            }
        }
        return normalized;
    }

    /** UC-16.3: Determine the next mandatory fulfillment status. */
    public static String nextStatus(String currentStatus) {
        String current = normalize(currentStatus);
        String next = null;
        if ("PENDING_CONFIRMATION".equals(current)) {
            next = "CONFIRMED";
        } else if ("CONFIRMED".equals(current)) {
            next = "PACKING";
        } else if ("PACKING".equals(current)) {
            next = "SHIPPING";
        } else if ("SHIPPING".equals(current)) {
            next = "COMPLETED";
        }
        return next;
    }

    /** UC-16.3/16.4: The submitted action must match the next permitted step. */
    public static String requestedStatus(String currentStatus, String action) {
        String next = nextStatus(currentStatus);
        String requested = null;
        if (next != null) {
            String expectedAction = "CONFIRMED".equals(next) ? "confirm" : "nextStep";
            if (expectedAction.equals(action)) {
                requested = next;
            }
        }
        return requested;
    }
}
