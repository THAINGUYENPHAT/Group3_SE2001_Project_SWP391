package service;

import dao.NotificationDAO;
import dao.OrderInventoryDAO;
import dao.OrderPolicyDAO;
import dao.OrderWorkflowDAO;
import dao.RefundDAO;
import dao.SkuAssignmentDAO;
import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import model.OrderWorkflowState;

public final class OrderWorkflowService {

    private static final boolean ORDER_WORKFLOW_ENABLED = true;

    private enum CancellationAction {
        CUSTOMER_CANCEL, STAFF_CANCEL, APPROVE_REQUEST, REJECT_REQUEST
    }

    private final OrderWorkflowDAO workflow = new OrderWorkflowDAO();
    private final OrderInventoryDAO inventory = new OrderInventoryDAO();


    public static boolean isWorkflowEnabled() {
        return ORDER_WORKFLOW_ENABLED;
    }


    /**
     * UC-16.3 / UC-16.4: Assign SKUs and deduct stock together at approval.
     * Commit inventory, order status, history and notification together.
     */
    public String advanceOrder(int staffId, int orderId, String action,
            String expectedStatus, String[] physicalSkus, int courierId) throws SQLException {

        validateInput(staffId, orderId);

        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);

            try {
                int employeeId = workflow.requireOrderEmployeeId(connection, staffId);

                OrderWorkflowState order = workflow.lockOrder(
                        connection, orderId, null
                );

                // BR-23: Block progress during cancellation review.
                if ("PENDING".equals(order.getCancelRequestStatus())) {
                    throw new IllegalArgumentException(
                            "Đơn đang chờ duyệt hủy."
                    );
                }

                if (order.isStockRestored()) {
                    throw new IllegalArgumentException(
                            "Đơn đã hoàn kho."
                    );
                }

                // BR-24: Reject stale requests and invalid transitions.
                String current = OrderStatusPolicy.normalize(
                        order.getOrderStatus()
                );

                if (current == null
                        || !current.equals(OrderStatusPolicy.normalize(expectedStatus))) {

                    throw new IllegalArgumentException(
                            "Trạng thái đơn đã thay đổi. Vui lòng tải lại."
                    );
                }

                String next = OrderStatusPolicy.requestedStatus(
                        current, action
                );

                if (next == null) {
                    throw new IllegalArgumentException(
                            "Thao tác không đúng trình tự."
                    );
                }

                validatePayment(order);

                // Assign physical units and deduct stock only at confirmation.
                if ("CONFIRMED".equals(next)) {
                    new SkuAssignmentDAO().assign(
                            connection, staffId, orderId, physicalSkus
                    );
                    inventory.deduct(connection, orderId, employeeId);
                } else {
                    new SkuAssignmentDAO().validateAssigned(connection, orderId);
                    if (!inventory.wasDeducted(connection, orderId)) {
                        throw new IllegalArgumentException(
                                "Đơn chưa có ghi nhận trừ kho khi xác nhận. "
                                + "Vui lòng kiểm tra lại trước khi xử lý tiếp."
                        );
                    }
                }

                if ("SHIPPING".equals(next)) {
                    new dao.DeliveryDAO().dispatchOrder(connection, orderId, courierId);
                } else if ("COMPLETED".equals(next)) {
                    new dao.DeliveryDAO().completeOrder(connection, orderId);
                }

                // BR-24: Record the transition and notify the customer.
                workflow.advance(connection, order, next);

                workflow.addHistory(
                        connection, order, next, "STAFF", staffId, null
                );

                notifyCustomer(connection, orderId, next);

                connection.commit();

                return next;

            } catch (SQLException | RuntimeException ex) {
                rollback(connection, ex);
                throw ex;
            }
        }
    }

    private static void validatePayment(OrderWorkflowState order) {

        String method = order.getPaymentMethod();
        String status = order.getPaymentStatus();

        if ("COD".equals(method)) {

            if (!"UNPAID".equals(status) && !isFreeOrder(order)) {
                throw new IllegalArgumentException(
                        "Trạng thái thanh toán COD không hợp lệ."
                );
            }

        } else if ("VNPAY".equals(method) || "MOMO".equals(method)) {

            if (!"PAID".equals(status)) {
                throw new IllegalArgumentException(
                        "Đơn online chưa thanh toán thành công."
                );
            }

        } else {
            throw new IllegalArgumentException(
                    "Phương thức thanh toán không hợp lệ."
            );
        }
    }

    /**
     * BR-20 limits pre-dispatch cancellation to orders that have not yet reached shipping or a
     * terminal state.
     */
    public static boolean canCancel(String status) {
        return Arrays.asList(
                "PENDING_PAYMENT",
                "PENDING_CONFIRMATION",
                "CONFIRMED",
                "PACKING"
        ).contains(OrderStatusPolicy.statusKey(status));
    }

    private static boolean requiresCancellationApproval(
            OrderWorkflowState order) {

        return requiresCancellationReview(order.getOrderStatus(),
                order.getPaymentMethod(), order.getPaymentStatus(),
                order.getTotalAmount());
    }

    /**
     * UC-8.4 (BR-20) allows a customer to request cancellation of a positive paid VNPay order
     * only at PENDING_CONFIRMATION or CONFIRMED.
     */
    public static boolean canCustomerCancel(String status, String method,
            String paymentStatus, BigDecimal amount) {
        String current = OrderStatusPolicy.statusKey(status);
        if (!canCancel(current)) {
            return false;
        }
        if (isPaidOnline(method, paymentStatus, amount)) {
            return "VNPAY".equals(method)
                    && ("PENDING_CONFIRMATION".equals(current)
                    || "CONFIRMED".equals(current));
        }
        return true;
    }

    /**
     * UC-8.4 (BR-20) requires approval for eligible paid online orders and for other eligible
     * orders at CONFIRMED or PACKING.
     */
    public static boolean requiresCancellationReview(String status, String method,
            String paymentStatus, BigDecimal amount) {
        if (!canCustomerCancel(status, method, paymentStatus, amount)) {
            return false;
        }
        String current = OrderStatusPolicy.statusKey(status);
        return isPaidOnline(method, paymentStatus, amount)
                || "CONFIRMED".equals(current) || "PACKING".equals(current);
    }

    /**
     * UC-8.4 AF06 passes the status shown on the confirmation form to the transaction for
     * comparison with the locked order.
     */
    public String customerCancel(int userId, int orderId,
            String reason, String expectedStatus) throws SQLException {

        return cancelOrReview(
                userId, orderId,
                CancellationAction.CUSTOMER_CANCEL,
                reason, expectedStatus, null
        );
    }

    public String staffCancel(int staffId, int orderId,
            String reason) throws SQLException {

        return cancelOrReview(
                staffId, orderId,
                CancellationAction.STAFF_CANCEL,
                reason, null, null
        );
    }

    /**
     * UC-8.4 (BR-21) submits the employee's decision with the version of the cancellation request
     * they reviewed.
     */
    public String review(int staffId, int orderId, boolean approve,
            String note, String expectedRequestVersion) throws SQLException {

        CancellationAction action = approve
                ? CancellationAction.APPROVE_REQUEST
                : CancellationAction.REJECT_REQUEST;

        return cancelOrReview(
                staffId, orderId, action,
                note, null, expectedRequestVersion
        );
    }

    /**
     * UC-8.4 / UC-16.5: Check ownership or staff permission before processing
     * cancellation and review requests in a single transaction.
     */
    private String cancelOrReview(int actorId, int orderId,
            CancellationAction action, String input, String expectedStatus,
            String expectedRequestVersion) throws SQLException {

        validateInput(actorId, orderId);

        boolean customer = action == CancellationAction.CUSTOMER_CANCEL;

        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);

            try {
                if (!customer) {
                    workflow.requireOrderEmployeeId(connection, actorId);
                }

                OrderWorkflowState order = workflow.lockOrder(
                        connection, orderId, customer ? actorId : null
                );

                String result;

                if ("CANCELLED".equals(order.getOrderStatus())) {

                    result = "UNCHANGED";

                } else if (customer && !order.getOrderStatus().equals(expectedStatus)) {
                    throw new IllegalArgumentException(
                            "Trạng thái đơn đã thay đổi. Vui lòng kiểm tra lại trước khi hủy.");

                } else if (!canCancel(order.getOrderStatus())
                        || order.isStockRestored()) {

                    throw new IllegalArgumentException(
                            "Đơn không còn đủ điều kiện hủy."
                    );

                } else if (customer) {

                    result = cancelAsCustomer(
                            connection, order, actorId, input
                    );

                } else if (action == CancellationAction.STAFF_CANCEL) {

                    if ("PENDING".equals(order.getCancelRequestStatus())) {
                        throw new IllegalArgumentException(
                                "Hãy xử lý yêu cầu hủy đang chờ."
                        );
                    }

                    result = cancelOrder(
                            connection, order, actorId,
                            "STAFF", validateReason(input), false
                    );

                } else {

                    boolean approve =
                            action == CancellationAction.APPROVE_REQUEST;

                    result = reviewRequest(
                            connection, order, actorId, approve,
                            validateReason(input), expectedRequestVersion
                    );
                }

                connection.commit();

                return result;

            } catch (SQLException | RuntimeException ex) {
                rollback(connection, ex);
                throw ex;
            }
        }
    }

    /**
     * UC-8.4 (BR-20) reuses a pending request, records a reason for staff review or
     * cancels directly when permitted.
     */
    private String cancelAsCustomer(Connection connection,
            OrderWorkflowState order, int userId,
            String reason) throws SQLException {

        if ("PENDING".equals(order.getCancelRequestStatus())) {
            return "REQUESTED";
        }

        if (!canCustomerCancel(order.getOrderStatus(), order.getPaymentMethod(),
                order.getPaymentStatus(), order.getTotalAmount())) {

            throw new IllegalArgumentException(
                    "Đơn không còn đủ điều kiện gửi yêu cầu hủy."
            );
        }

        if (requiresCancellationApproval(order)) {

            String note = validateReason(reason);

            workflow.requestCancellation(connection, order, note);

            workflow.addHistory(
                    connection, order,
                    order.getOrderStatus(),
                    "CUSTOMER", userId, note
            );

            return "REQUESTED";
        }

        String note = reason == null || reason.trim().isEmpty()
                ? "Khách hàng tự hủy đơn trước khi xác nhận."
                : validateReason(reason);

        return cancelOrder(
                connection, order, userId,
                "CUSTOMER", note, false
        );
    }

    /**
     * BR-21: Review only the pending request shown to the staff member.
     * Rejection keeps the order status and reservation unchanged.
     */
    private String reviewRequest(Connection connection,
            OrderWorkflowState order, int staffId,
            boolean approve, String note,
            String expectedVersion) throws SQLException {

        if (!"PENDING".equals(order.getCancelRequestStatus())
                || !requiresCancellationApproval(order)) {

            throw new IllegalArgumentException(
                    "Không còn yêu cầu hủy đang chờ."
            );
        }

        if (expectedVersion == null
                || !expectedVersion.equals(order.getCancelRequestVersion())) {

            throw new IllegalArgumentException(
                    "Yêu cầu hủy đã thay đổi. Vui lòng tải lại."
            );
        }

        if (!approve) {

            workflow.reviewCancellation(
                    connection, order, staffId, false, note
            );

            workflow.addHistory(
                    connection, order,
                    order.getOrderStatus(),
                    "STAFF", staffId, note
            );

            if (!NotificationDAO.createCancellationRejectionNotification(
                    connection, order.getOrderId(), note)) {
                throw new SQLException("Không tạo được thông báo từ chối yêu cầu hủy.");
            }

            return "REJECTED";
        }

        return cancelOrder(
                connection, order, staffId,
                "STAFF", note, true
        );
    }

    /**
     * UC-8.4 (BR-22, BR-26, BR-32) reverses stock once, opens any required refund and records the
     * outcome. Only customer-initiated cancellations count toward the limit.
     */
    private String cancelOrder(Connection connection,
            OrderWorkflowState order, int actorId,
            String actorType, String note,
            boolean approveRequest) throws SQLException {

        if ("COD".equals(order.getPaymentMethod())
                && !"UNPAID".equals(order.getPaymentStatus())
                && !isFreeOrder(order)) {

            throw new IllegalArgumentException(
                    "Đơn COD đã thu tiền cần được đối soát trước khi hủy."
            );
        }

        boolean paidOnline = isPaidOnline(
                order.getPaymentMethod(),
                order.getPaymentStatus(),
                order.getTotalAmount());

        if (paidOnline && !canCustomerCancel(order.getOrderStatus(),
                order.getPaymentMethod(), order.getPaymentStatus(),
                order.getTotalAmount())) {

            throw new IllegalArgumentException(
                    "Đơn đã thanh toán online chỉ được hủy trước khi đóng gói."
            );
        }

        int orderId = order.getOrderId();

        if (approveRequest) {
            workflow.reviewCancellation(
                    connection, order, actorId, true, note
            );
        }

        // BR-22 counts an approved customer request even when an employee performs the cancellation.
        boolean customerSource =
                "CUSTOMER".equals(actorType) || approveRequest;

        boolean deducted = ("CONFIRMED".equals(order.getOrderStatus())
                || "PACKING".equals(order.getOrderStatus()))
                && inventory.wasDeducted(connection, orderId);
        boolean inspectBeforeRestock = deducted && "PACKING".equals(order.getOrderStatus());
        workflow.cancel(connection, order, customerSource, deducted && !inspectBeforeRestock);

        if (deducted && !inspectBeforeRestock) {
            int employeeId = workflow.requireOrderEmployeeId(connection, actorId);
            inventory.restore(connection, orderId, employeeId);
        }

        // BR-32: Create the refund obligation atomically with cancellation.
        // The existing Refund screen processes repayment outside the website.
        if (paidOnline) {
            int employeeId = workflow.requireOrderEmployeeId(connection, actorId);
            RefundDAO.createOrderCancellationRefunds(connection, orderId, employeeId);
        }

        workflow.addHistory(
                connection, order,
                "CANCELLED", actorType, actorId, note
        );

        notifyCustomer(connection, orderId, "CANCELLED");

        if (customerSource) {
            new OrderPolicyDAO().recordCancellation(
                    connection, order.getAccountId(), orderId
            );
        }

        return "CANCELLED";
    }

    /**
     * BR-20 treats only a positive paid online balance as a collected payment. A zero-total order
     * does not require a payment refund.
     */
    public static boolean isPaidOnline(String method,
            String status, BigDecimal totalAmount) {

        return ("VNPAY".equals(method) || "MOMO".equals(method))
                && "PAID".equals(status)
                && totalAmount.signum() > 0;
    }

    private static boolean isFreeOrder(OrderWorkflowState order) {
        return "PAID".equals(order.getPaymentStatus())
                && order.getTotalAmount().signum() == 0;
    }

    /**
     * UC-8.4 AF02 requires a nonblank cancellation request reason of at most 500 characters after
     * trimming.
     */
    private static String validateReason(String value) {

        if (value == null || value.trim().isEmpty()
                || value.trim().length() > 500) {

            throw new IllegalArgumentException(
                    "Vui lòng nhập lý do từ 1 đến 500 ký tự."
            );
        }

        return value.trim();
    }

    private static void validateInput(int actorId, int orderId) {

        if (!ORDER_WORKFLOW_ENABLED) {
            throw new IllegalArgumentException(
                    "Chức năng xử lý đơn đang được cập nhật."
            );
        }

        if (actorId <= 0 || orderId <= 0) {
            throw new IllegalArgumentException(
                    "Thông tin đơn hàng không hợp lệ."
            );
        }
    }

    private Connection openConnection() throws SQLException {

        Connection connection = new DBContext().getConnection();

        if (connection == null) {
            throw new SQLException(
                    "Không kết nối được cơ sở dữ liệu."
            );
        }

        return connection;
    }

    /**
     * BR-24 requires the customer notification to succeed in the same transaction as the order
     * status change.
     */
    private void notifyCustomer(Connection connection,
            int orderId, String status) throws SQLException {

        if (!NotificationDAO.createOrderStatusNotification(
                connection, orderId, status)) {

            throw new SQLException(
                    "Không tạo được thông báo đơn hàng."
            );
        }
    }

    private static void rollback(Connection connection,
            Exception failure) {

        try {
            connection.rollback();
        } catch (SQLException ex) {
            failure.addSuppressed(ex);
        }
    }
}
