package service;

import java.util.Locale;

public final class OrderStatusPolicy {

    private OrderStatusPolicy() {
    }

    // 1. NORMALIZE STATUS

    public static String normalize(String status) {

        if (status == null) {
            return null;
        }

        switch (status.trim().toUpperCase(Locale.ROOT)) {

            case "PENDING":
            case "PENDING_CONFIRMATION":
                return "PENDING_CONFIRMATION";

            case "PENDING_PAYMENT":
                return "PENDING_PAYMENT";

            case "CONFIRMED":
                return "CONFIRMED";

            case "PACKING":
                return "PACKING";

            case "SHIPPING":
                return "SHIPPING";

            case "COMPLETED":
                return "COMPLETED";

            case "CANCELLED":
                return "CANCELLED";

            case "EXPIRED":
                return "EXPIRED";

            case "RETURNED":
                return "RETURNED";

            default:
                return null;
        }
    }

    // 2. GET NEXT STATUS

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

    // 3. VALIDATE REQUESTED ACTION

    public static String requestedStatus(
            String currentStatus,
            String action) {

        String next = nextStatus(currentStatus);

        if (next == null) {
            return null;
        }

        if ("confirm".equals(action)) {

            return "CONFIRMED".equals(next)
                    ? next
                    : null;
        }

        if ("nextStep".equals(action)) {

            return !"CONFIRMED".equals(next)
                    ? next
                    : null;
        }

        return null;
    }
}