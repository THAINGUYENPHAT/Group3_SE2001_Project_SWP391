package service;

import dao.ReturnExchangeDAO;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ReturnExchangeService {

    private final ReturnExchangeDAO returnExchangeDAO;

    public ReturnExchangeService() {
        this.returnExchangeDAO = new ReturnExchangeDAO();
    }

    public ReturnExchangeService(
            ReturnExchangeDAO returnExchangeDAO) {

        if (returnExchangeDAO == null) {
            throw new IllegalArgumentException(
                    "ReturnExchangeDAO không được null.");
        }

        this.returnExchangeDAO = returnExchangeDAO;
    }

    public boolean canRequest(
            int orderId,
            int userId) throws SQLException {

        if (orderId <= 0 || userId <= 0) {
            return false;
        }

        return returnExchangeDAO.canRequest(orderId, userId);
    }

    public List<Map<String, Object>> getOrderItems(
            int orderId,
            int userId) throws SQLException {

        if (!canRequest(orderId, userId)) {
            throw new IllegalArgumentException(
                    "Đơn hàng không đủ điều kiện trả hàng "
                    + "hoặc đã quá hạn 7 ngày.");
        }

        return returnExchangeDAO.getOrderItems(
                orderId,
                userId
        );
    }

    public int createRequest(
            int orderId,
            int userId,
            String requestType,
            String reason,
            List<Map<String, Integer>> items)
            throws SQLException {

        if (!"RETURN".equals(requestType)) {
            throw new IllegalArgumentException(
                    "Hệ thống chỉ hỗ trợ yêu cầu trả hàng.");
        }

        if (!canRequest(orderId, userId)) {
            throw new IllegalArgumentException(
                    "Đơn hàng không đủ điều kiện trả hàng "
                    + "hoặc đã quá hạn 7 ngày.");
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Vui lòng nhập lý do trả hàng.");
        }

        String normalizedReason = reason.trim();

        if (normalizedReason.length() > 1000) {
            throw new IllegalArgumentException(
                    "Lý do trả hàng không được vượt quá "
                    + "1000 ký tự.");
        }

        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException(
                    "Vui lòng chọn ít nhất một SKU muốn trả.");
        }

        // BR-47: DAO kiểm tra giới hạn 5 SKU hoặc toàn bộ đơn hàng
        // dựa trên dữ liệu gốc, trong cùng transaction tạo yêu cầu.
        Set<Integer> selectedIds = new HashSet<>();
        for (Map<String, Integer> item : items) {

            if (item == null
                    || item.get("orderItemId") == null
                    || item.get("quantity") == null) {

                throw new IllegalArgumentException(
                        "Thông tin sản phẩm trả hàng "
                        + "không hợp lệ.");
            }

            int orderItemId = item.get("orderItemId");
            int quantity = item.get("quantity");

            if (orderItemId <= 0) {
                throw new IllegalArgumentException(
                        "Mã sản phẩm trong đơn hàng "
                        + "không hợp lệ.");
            }

            if (quantity != 1) {
                throw new IllegalArgumentException(
                        "Mỗi SKU vật lý chỉ có số lượng trả bằng 1.");
            }

            if (!selectedIds.add(orderItemId)) {
                throw new IllegalArgumentException(
                        "Không được chọn trùng SKU vật lý.");
            }
        }

        return returnExchangeDAO.createRequest(
                orderId,
                userId,
                "RETURN",
                normalizedReason,
                items
        );
    }

    public Map<String, Object> previewRefund(int orderId, int accountId, String[] selected)
            throws SQLException {
        if (selected == null || selected.length == 0) {
            throw new IllegalArgumentException("Vui lòng chọn sản phẩm muốn trả.");
        }
        Set<Integer> ids = new HashSet<>();
        for (String value : selected) {
            try {
                int id = Integer.parseInt(value);
                if (id <= 0 || !ids.add(id)) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Danh sách sản phẩm không hợp lệ.");
            }
        }
        return returnExchangeDAO.previewRefund(orderId, accountId, ids);
    }

    // UC-13.2
    public List<Map<String, Object>> getCustomerRequests(int accountId)
            throws SQLException {
        if (accountId <= 0) {
            throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        }
        return returnExchangeDAO.getCustomerRequests(accountId);
    }

    // UC-13.3
    public Map<String, Object> getCustomerRequestDetail(int requestId, int accountId)
            throws SQLException {
        if (requestId <= 0 || accountId <= 0) {
            return null;
        }
        return returnExchangeDAO.getCustomerRequestDetail(requestId, accountId);
    }

    public List<Map<String, Object>> getAllRequests()
            throws SQLException {

        return returnExchangeDAO.getAllRequests();
    }

    public List<Map<String, Object>> getRequestItems(
            int requestId) throws SQLException {

        if (requestId <= 0) {
            throw new IllegalArgumentException(
                    "Mã yêu cầu trả hàng không hợp lệ.");
        }

        return returnExchangeDAO.getRequestItems(requestId);
    }

    // UC-24: detail and read-only refund summary for the staff view.
    public Map<String, Object> getStaffRequestDetail(int requestId) throws SQLException {
        if (requestId <= 0) {
            throw new IllegalArgumentException("Mã yêu cầu trả hàng không hợp lệ.");
        }
        return returnExchangeDAO.getStaffRequestDetail(requestId);
    }

    public boolean reviewRequest(
            int requestId,
            int staffId,
            String newStatus,
            String staffNote) throws SQLException {

        if (requestId <= 0 || staffId <= 0) {
            throw new IllegalArgumentException(
                    "Mã yêu cầu hoặc mã nhân viên "
                    + "không hợp lệ.");
        }

        if (!"APPROVED".equals(newStatus)
                && !"REJECTED".equals(newStatus)) {

            throw new IllegalArgumentException(
                    "Trạng thái xử lý trả hàng "
                    + "không hợp lệ.");
        }

        String normalizedNote
                = staffNote == null ? "" : staffNote.trim();

        if (normalizedNote.length() > 1000) {
            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá "
                    + "1000 ký tự.");
        }

        if ("REJECTED".equals(newStatus)
                && normalizedNote.isEmpty()) {

            throw new IllegalArgumentException(
                    "Vui lòng nhập lý do từ chối "
                    + "yêu cầu trả hàng.");
        }

        return returnExchangeDAO.reviewRequest(
                requestId,
                staffId,
                newStatus,
                normalizedNote
        );
    }

    public boolean receiveReturnProduct(
            int requestId,
            int requestProductId,
            int staffAccountId,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin tiếp nhận hàng không hợp lệ."
            );
        }

        String normalizedNote = note == null
                ? ""
                : note.trim();

        if (normalizedNote.length() > 1000) {

            throw new IllegalArgumentException(
                    "Ghi chú không được vượt quá 1000 ký tự."
            );
        }

        return returnExchangeDAO.receiveReturnProduct(
                requestId,
                requestProductId,
                staffAccountId,
                normalizedNote
        );
    }

    public boolean inspectReturnProduct(
            int requestId,
            int requestProductId,
            int staffAccountId,
            boolean passed,
            boolean restock,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin kiểm tra sản phẩm không hợp lệ."
            );
        }

        if (note == null
                || note.trim().isEmpty()
                || note.trim().length() > 900) {

            throw new IllegalArgumentException(
                    "Ghi chú QC phải từ 1 đến 900 ký tự."
            );
        }

        if (!passed && restock) {

            throw new IllegalArgumentException(
                    "Sản phẩm không đạt QC không được nhập kho."
            );
        }

        return returnExchangeDAO.inspectReturnProduct(
                requestId,
                requestProductId,
                staffAccountId,
                passed,
                restock,
                note.trim()
        );
    }

    public void processRefund(
            int requestId,
            int requestProductId,
            int staffAccountId,
            String action,
            String referenceCode,
            String note)
            throws SQLException {

        if (requestId <= 0
                || requestProductId <= 0
                || staffAccountId <= 0) {

            throw new IllegalArgumentException(
                    "Thông tin hoàn tiền không hợp lệ."
            );
        }

        if (!"createRefund".equals(action)) {
            throw new IllegalArgumentException(
                    "Thao tác hoàn tiền không hợp lệ."
            );
        }

        returnExchangeDAO.processRefund(
                requestId,
                requestProductId,
                staffAccountId,
                action,
                referenceCode,
                note
        );
    }
}
