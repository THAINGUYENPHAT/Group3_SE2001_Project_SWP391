package dao;

import db.DBContext;
import model.ProductReview;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductReviewDAO {

    private static final Logger LOGGER =
            Logger.getLogger(ProductReviewDAO.class.getName());

    public static final int SAVE_FAILED = -1;
    public static final int ALREADY_REVIEWED = -2;
    public static final int RATE_LIMIT_REACHED = -3;
    public static final int NOT_ELIGIBLE = -4;

    private static final String REVIEW_SELECT =
            "SELECT pr.review_id, c.account_id AS user_id, "
            + "pr.order_product_id AS order_item_id, pr.sku_id, "
            + "pr.rating, pr.comment, pr.created_at ";

    // 1. Kết nối Database
    private Connection getConnection() throws SQLException {
        Connection conn = new DBContext().getConnection();

        if (conn == null) {
            throw new SQLException("Cannot connect to OECS database");
        }

        return conn;
    }

    // 2. Lấy danh sách đánh giá của Customer
    public List<Map<String, Object>> getReviewsByCustomerAccountId(
            int accountId) throws SQLException {

        List<Map<String, Object>> reviews = new ArrayList<>();
        Map<Integer, Map<String, Object>> byReviewId = new HashMap<>();

        if (accountId <= 0) {
            return reviews;
        }

        String sql = "SELECT pr.review_id, "
                + "COALESCE(op.product_name_snapshot, p.product_name) AS product_name, "
                + "pr.rating, pr.comment, pr.created_at, pr.is_hidden, "
                + "CASE WHEN pr.created_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id AND r.request_status <> 'CANCELLED') "
                + "THEN CAST(1 AS BIT) "
                + "ELSE CAST(0 AS BIT) END AS can_edit "
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c, "
                + "dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU sku, "
                + "dbo.PRODUCT_VARIANT pv, dbo.PRODUCT p "
                + "WHERE c.customer_id = pr.customer_id "
                + "AND op.order_product_id = pr.order_product_id "
                + "AND sku.sku_id = pr.sku_id "
                + "AND pv.variant_id = sku.variant_id "
                + "AND p.product_id = pv.product_id "
                + "AND c.account_id = ? "
                + "ORDER BY pr.created_at DESC, pr.review_id DESC";

        String imageSql = "SELECT ri.review_id, ri.image_url "
                + "FROM dbo.REVIEW_IMAGES ri, dbo.PRODUCT_REVIEW pr, "
                + "dbo.CUSTOMER c "
                + "WHERE pr.review_id = ri.review_id "
                + "AND c.customer_id = pr.customer_id "
                + "AND c.account_id = ? "
                + "ORDER BY ri.image_id";

        try (Connection conn = getConnection()) {

            // Lấy danh sách Review
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int reviewId = rs.getInt("review_id");

                        Map<String, Object> item = new HashMap<>();

                        item.put("reviewId", reviewId);
                        item.put("productName", rs.getString("product_name"));
                        item.put("rating", rs.getInt("rating"));
                        item.put("comment", rs.getString("comment"));
                        item.put("createdAt", rs.getTimestamp("created_at"));
                        item.put("isHidden", rs.getBoolean("is_hidden"));
                        item.put("canEdit", rs.getBoolean("can_edit"));
                        item.put("images", new ArrayList<String>());

                        reviews.add(item);
                        byReviewId.put(reviewId, item);
                    }
                }
            }

            // Lấy hình ảnh Review
            try (PreparedStatement ps = conn.prepareStatement(imageSql)) {
                ps.setInt(1, accountId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        int reviewId = rs.getInt("review_id");

                        Map<String, Object> item =
                                byReviewId.get(reviewId);

                        if (item != null) {
                            @SuppressWarnings("unchecked")
                            List<String> images =
                                    (List<String>) item.get("images");

                            images.add(rs.getString("image_url"));
                        }
                    }
                }
            }
        }

        return reviews;
    }

    // 3. Kiểm tra quyền chỉnh sửa Review trong 7 ngày
    public boolean canEditReview(int reviewId, int accountId)
            throws SQLException {

        if (reviewId <= 0 || accountId <= 0) {
            return false;
        }

        String sql = "SELECT 1 "
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c, "
                + "dbo.ORDER_PRODUCT op "
                + "WHERE c.customer_id = pr.customer_id "
                + "AND op.order_product_id = pr.order_product_id "
                + "AND pr.review_id = ? "
                + "AND c.account_id = ? "
                + "AND pr.created_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id AND r.request_status <> 'CANCELLED')";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reviewId);
            ps.setInt(2, accountId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // 4. Lấy Customer ID từ Account ID
    private int getCustomerId(Connection conn, int accountId)
            throws SQLException {

        String sql = "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + "WHERE account_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("customer_id");
                }
            }
        }

        return -1;
    }

    // 5. Lấy SKU ID từ sản phẩm trong đơn hàng
    public int getSkuIdByOrderItemId(int orderItemId) {

        String sql = "SELECT sku_id "
                + "FROM dbo.ORDER_PRODUCT "
                + "WHERE order_product_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderItemId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("sku_id");
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy SKU từ sản phẩm trong đơn hàng", ex);
        }

        return -1;
    }

    // 6. Kiểm tra điều kiện đánh giá sản phẩm
    public boolean canReview(int userId, int orderItemId, int skuId) {

        String sql = "SELECT 1 "
                + "FROM dbo.ORDER_PRODUCT op, dbo.[ORDER] o, dbo.CUSTOMER c "
                + "WHERE op.order_id = o.order_id "
                + "AND o.customer_id = c.customer_id "
                + "AND op.order_product_id = ? "
                + "AND op.sku_id = ? "
                + "AND c.account_id = ? "
                + "AND o.order_status = 'COMPLETED' "
                + "AND o.delivered_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) "
                + "AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS ( "
                + "SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id "
                + ") "
                + "AND NOT EXISTS ( "
                + "SELECT 1 "
                + "FROM dbo.PRODUCT_REVIEW pr "
                + "WHERE pr.order_product_id = op.order_product_id "
                + ")";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderItemId);
            ps.setInt(2, skuId);
            ps.setInt(3, userId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi kiểm tra quyền đánh giá", ex);
        }

        return false;
    }

    // 7. Kiểm tra sản phẩm đã được đánh giá chưa
    public boolean alreadyReviewed(int orderItemId) {

        String sql = "SELECT review_id "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WHERE order_product_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderItemId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi kiểm tra đánh giá tồn tại", ex);
        }

        return false;
    }

    // 8. Thêm đánh giá sản phẩm
    public int insertReview(ProductReview review) {

        if (review == null
                || review.getUserId() <= 0
                || review.getOrderItemId() <= 0
                || review.getSkuId() <= 0
                || review.getRating() < 1
                || review.getRating() > 5
                || (review.getComment() != null
                && review.getComment().length() > 2000)) {

            return NOT_ELIGIBLE;
        }

        String lockCustomerSql = "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE account_id = ?";

        String eligibleSql = "SELECT 1 "
                + "FROM dbo.ORDER_PRODUCT op, dbo.[ORDER] o "
                + "WHERE op.order_id = o.order_id "
                + "AND op.order_product_id = ? "
                + "AND op.sku_id = ? "
                + "AND o.customer_id = ? "
                + "AND o.order_status = 'COMPLETED' "
                + "AND o.delivered_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) "
                + "AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS ( "
                + "SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id "
                + ")";

        String existingSql = "SELECT 1 "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WHERE order_product_id = ?";

        String countSql = "SELECT COUNT(*) "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WHERE customer_id = ? "
                + "AND created_at >= DATEADD(MINUTE, -10, DATEADD(HOUR, 7, SYSUTCDATETIME()))";

        String insertSql = "INSERT INTO dbo.PRODUCT_REVIEW "
                + "(customer_id, order_product_id, sku_id, "
                + "rating, comment, created_at) "
                + "VALUES (?, ?, ?, ?, ?, DATEADD(HOUR, 7, SYSUTCDATETIME()))";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {
                int customerId;

                // Kiểm tra Customer
                try (PreparedStatement ps =
                        conn.prepareStatement(lockCustomerSql)) {

                    ps.setInt(1, review.getUserId());

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            conn.rollback();
                            return NOT_ELIGIBLE;
                        }

                        customerId = rs.getInt("customer_id");
                    }
                }

                // Kiểm tra quyền đánh giá đơn hàng
                try (PreparedStatement ps =
                        conn.prepareStatement(eligibleSql)) {

                    ps.setInt(1, review.getOrderItemId());
                    ps.setInt(2, review.getSkuId());
                    ps.setInt(3, customerId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return NOT_ELIGIBLE;
                        }
                    }
                }

                // Kiểm tra đánh giá trùng
                try (PreparedStatement ps =
                        conn.prepareStatement(existingSql)) {

                    ps.setInt(1, review.getOrderItemId());

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return ALREADY_REVIEWED;
                        }
                    }
                }

                // Giới hạn 10 đánh giá trong 10 phút
                try (PreparedStatement ps =
                        conn.prepareStatement(countSql)) {

                    ps.setInt(1, customerId);

                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) >= 10) {
                            conn.rollback();
                            return RATE_LIMIT_REACHED;
                        }
                    }
                }

                // Thêm Review
                try (PreparedStatement ps =
                        conn.prepareStatement(insertSql,
                                Statement.RETURN_GENERATED_KEYS)) {

                    ps.setInt(1, customerId);
                    ps.setInt(2, review.getOrderItemId());
                    ps.setInt(3, review.getSkuId());
                    ps.setInt(4, review.getRating());
                    ps.setNString(5, review.getComment());

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return SAVE_FAILED;
                    }

                    try (ResultSet keys = ps.getGeneratedKeys()) {

                        if (!keys.next()) {
                            conn.rollback();
                            return SAVE_FAILED;
                        }

                        int reviewId = keys.getInt(1);

                        conn.commit();
                        return reviewId;
                    }
                }

            } catch (SQLException | RuntimeException ex) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }

                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Không thể tạo đánh giá", ex);

            return SAVE_FAILED;
        }
    }

    // 9. Thêm hình ảnh đánh giá
    public boolean insertReviewImage(int reviewId, String imageUrl) {

        if (reviewId <= 0
                || imageUrl == null
                || imageUrl.trim().isEmpty()
                || imageUrl.length() > 2048) {

            return false;
        }

        String lockSql = "SELECT review_id "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE review_id = ?";

        String countSql = "SELECT COUNT(*) "
                + "FROM dbo.REVIEW_IMAGES "
                + "WHERE review_id = ?";

        String insertSql = "INSERT INTO dbo.REVIEW_IMAGES "
                + "(review_id, image_url) "
                + "VALUES (?, ?)";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                // Kiểm tra Review tồn tại
                try (PreparedStatement ps =
                        conn.prepareStatement(lockSql)) {

                    ps.setInt(1, reviewId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                // Kiểm tra số lượng ảnh tối đa
                try (PreparedStatement ps =
                        conn.prepareStatement(countSql)) {

                    ps.setInt(1, reviewId);

                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();

                        if (rs.getInt(1) >= 3) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                // Thêm ảnh
                try (PreparedStatement ps =
                        conn.prepareStatement(insertSql)) {

                    ps.setInt(1, reviewId);
                    ps.setNString(2, imageUrl);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi thêm ảnh đánh giá", ex);
        }

        return false;
    }

    // 10. Lấy Review theo Review ID và Account ID
    public ProductReview getReviewByIdAndUserId(
            int reviewId, int userId) {

        ProductReview review = null;

        String sql = REVIEW_SELECT
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c "
                + "WHERE pr.customer_id = c.customer_id "
                + "AND pr.review_id = ? "
                + "AND c.account_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reviewId);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    review = mapReview(rs);
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy chi tiết đánh giá", ex);
        }

        if (review != null) {
            review.setImages(getReviewImages(reviewId));
        }

        return review;
    }

    // 11. Lấy danh sách hình ảnh của Review
    public List<String> getReviewImages(int reviewId) {

        List<String> images = new ArrayList<>();

        String sql = "SELECT image_url "
                + "FROM dbo.REVIEW_IMAGES "
                + "WHERE review_id = ? "
                + "ORDER BY image_id ASC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reviewId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    images.add(rs.getString("image_url"));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy ảnh đánh giá", ex);
        }

        return images;
    }

    // 12. Cập nhật đánh giá
    public boolean updateReview(ProductReview review) {

        if (review == null
                || review.getRating() < 1
                || review.getRating() > 5
                || (review.getComment() != null
                && review.getComment().length() > 2000)) {

            return false;
        }

        String sql = "UPDATE pr SET rating = ?, comment = ? "
                + "FROM dbo.PRODUCT_REVIEW pr "
                + "JOIN dbo.ORDER_PRODUCT op ON op.order_product_id = pr.order_product_id "
                + "WHERE pr.review_id = ? "
                + "AND pr.customer_id = (SELECT customer_id FROM dbo.CUSTOMER WHERE account_id = ?) "
                + "AND pr.created_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id AND r.request_status <> 'CANCELLED')";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, review.getRating());
            ps.setNString(2, review.getComment());
            ps.setInt(3, review.getReviewId());
            ps.setInt(4, review.getUserId());

            return ps.executeUpdate() == 1;

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi cập nhật đánh giá", ex);
        }

        return false;
    }

    // 13. Cập nhật đánh giá và hình ảnh
    public boolean updateReviewWithImages(
            ProductReview review,
            List<String> removeImages,
            List<String> newImages) throws SQLException {

        if (review == null
                || review.getRating() < 1
                || review.getRating() > 5
                || (review.getComment() != null
                && review.getComment().length() > 2000)) {

            throw new IllegalArgumentException(
                    "Dữ liệu đánh giá không hợp lệ.");
        }

        List<String> toRemove = removeImages == null
                ? new ArrayList<>() : removeImages;

        List<String> toAdd = newImages == null
                ? new ArrayList<>() : newImages;

        String lockSql = "SELECT pr.review_id "
                + "FROM dbo.PRODUCT_REVIEW pr WITH (UPDLOCK, HOLDLOCK) "
                + "JOIN dbo.ORDER_PRODUCT op ON op.order_product_id = pr.order_product_id "
                + "WHERE pr.review_id = ? "
                + "AND pr.customer_id = ? "
                + "AND pr.created_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id AND r.request_status <> 'CANCELLED')";

        String imageSql = "SELECT image_url "
                + "FROM dbo.REVIEW_IMAGES "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE review_id = ?";

        String updateSql = "UPDATE pr SET rating = ?, comment = ? "
                + "FROM dbo.PRODUCT_REVIEW pr "
                + "JOIN dbo.ORDER_PRODUCT op ON op.order_product_id = pr.order_product_id "
                + "WHERE pr.review_id = ? "
                + "AND pr.customer_id = ? "
                + "AND pr.created_at BETWEEN "
                + "DATEADD(DAY, -7, DATEADD(HOUR, 7, SYSUTCDATETIME())) AND DATEADD(HOUR, 7, SYSUTCDATETIME()) "
                + "AND NOT EXISTS (SELECT 1 "
                + "FROM dbo.RETURN_REQUEST_PRODUCT rp "
                + "JOIN dbo.RETURN_REQUEST r ON r.request_id = rp.request_id "
                + "WHERE r.order_id = op.order_id AND rp.sku_id = op.sku_id AND r.request_status <> 'CANCELLED')";

        String removeSql = "DELETE FROM dbo.REVIEW_IMAGES "
                + "WHERE review_id = ? "
                + "AND image_url = ?";

        String addSql = "INSERT INTO dbo.REVIEW_IMAGES "
                + "(review_id, image_url) "
                + "VALUES (?, ?)";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {
                int customerId =
                        getCustomerId(conn, review.getUserId());

                if (customerId <= 0) {
                    conn.rollback();
                    return false;
                }

                // Kiểm tra quyền chỉnh sửa Review
                try (PreparedStatement ps =
                        conn.prepareStatement(lockSql)) {

                    ps.setInt(1, review.getReviewId());
                    ps.setInt(2, customerId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                // Lấy danh sách ảnh hiện tại
                List<String> currentImageList = new ArrayList<>();

                try (PreparedStatement ps =
                        conn.prepareStatement(imageSql)) {

                    ps.setInt(1, review.getReviewId());

                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            currentImageList.add(
                                    rs.getString("image_url"));
                        }
                    }
                }

                Set<String> currentImages =
                        new HashSet<>(currentImageList);

                Set<String> removalSet =
                        new HashSet<>(toRemove);

                // Kiểm tra ảnh cần xóa
                if (removalSet.size() != toRemove.size()
                        || !currentImages.containsAll(removalSet)) {

                    throw new IllegalArgumentException(
                            "Ảnh cần xóa không hợp lệ.");
                }

                int removedCount = 0;

                for (String url : currentImageList) {
                    if (removalSet.contains(url)) {
                        removedCount++;
                    }
                }

                int finalCount = currentImageList.size()
                        - removedCount + toAdd.size();

                // Kiểm tra tối đa 3 ảnh
                if (finalCount > 3) {
                    throw new IllegalArgumentException(
                            "Mỗi đánh giá chỉ có tối đa 3 ảnh.");
                }

                for (String url : toAdd) {
                    if (url == null
                            || url.trim().isEmpty()
                            || url.length() > 2048) {

                        throw new IllegalArgumentException(
                                "Đường dẫn ảnh không hợp lệ.");
                    }
                }

                // Cập nhật rating và comment
                try (PreparedStatement ps =
                        conn.prepareStatement(updateSql)) {

                    ps.setInt(1, review.getRating());
                    ps.setNString(2, review.getComment());
                    ps.setInt(3, review.getReviewId());
                    ps.setInt(4, customerId);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                // Xóa hình ảnh
                try (PreparedStatement ps =
                        conn.prepareStatement(removeSql)) {

                    for (String url : removalSet) {

                        ps.setInt(1, review.getReviewId());
                        ps.setNString(2, url);

                        if (ps.executeUpdate() <= 0) {
                            throw new SQLException(
                                    "Không thể xóa ảnh đánh giá.");
                        }
                    }
                }

                // Thêm hình ảnh mới
                try (PreparedStatement ps =
                        conn.prepareStatement(addSql)) {

                    for (String url : toAdd) {

                        ps.setInt(1, review.getReviewId());
                        ps.setNString(2, url);

                        if (ps.executeUpdate() != 1) {
                            throw new SQLException(
                                    "Không thể thêm ảnh đánh giá.");
                        }
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {

                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    ex.addSuppressed(rollbackError);
                }

                throw ex;
            }
        }
    }

    // 14. Xóa đánh giá
    public boolean deleteReview(int reviewId, int userId) {

        String lockSql = "SELECT review_id "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE review_id = ? "
                + "AND customer_id = ?";

        String deleteImagesSql = "DELETE FROM dbo.REVIEW_IMAGES "
                + "WHERE review_id = ?";

        String deleteReviewSql = "DELETE FROM dbo.PRODUCT_REVIEW "
                + "WHERE review_id = ? "
                + "AND customer_id = ?";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {
                int customerId = getCustomerId(conn, userId);

                if (customerId <= 0) {
                    conn.rollback();
                    return false;
                }

                // Kiểm tra quyền sở hữu Review
                try (PreparedStatement ps =
                        conn.prepareStatement(lockSql)) {

                    ps.setInt(1, reviewId);
                    ps.setInt(2, customerId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                // Xóa hình ảnh trước
                try (PreparedStatement ps =
                        conn.prepareStatement(deleteImagesSql)) {

                    ps.setInt(1, reviewId);
                    ps.executeUpdate();
                }

                // Xóa Review
                try (PreparedStatement ps =
                        conn.prepareStatement(deleteReviewSql)) {

                    ps.setInt(1, reviewId);
                    ps.setInt(2, customerId);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Không thể xóa đánh giá", ex);
        }

        return false;
    }

    // 15. Lấy danh sách đánh giá theo SKU ID
    public List<ProductReview> getReviewsBySkuId(int skuId) {

        List<ProductReview> reviews = new ArrayList<>();

        String sql = REVIEW_SELECT
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c "
                + "WHERE pr.customer_id = c.customer_id "
                + "AND pr.sku_id = ? "
                + "AND pr.is_hidden = 0 "
                + "ORDER BY pr.created_at DESC, pr.review_id DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    reviews.add(mapReview(rs));
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy đánh giá theo SKU", ex);
        }

        for (ProductReview review : reviews) {
            review.setImages(
                    getReviewImages(review.getReviewId()));
        }

        return reviews;
    }

    // 16. Lấy danh sách đánh giá theo Product ID
    public List<ProductReview> getReviewsByProductId(int productId) {

        List<ProductReview> reviews = new ArrayList<>();

        String sql = REVIEW_SELECT
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c, "
                + "dbo.PRODUCT_SKU ps, dbo.PRODUCT_VARIANT pv "
                + "WHERE pr.customer_id = c.customer_id "
                + "AND pr.sku_id = ps.sku_id "
                + "AND ps.variant_id = pv.variant_id "
                + "AND pv.product_id = ? "
                + "AND pr.is_hidden = 0 "
                + "ORDER BY pr.created_at DESC, pr.review_id DESC";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    reviews.add(mapReview(rs));
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Lỗi tải đánh giá cho sản phẩm ID " + productId,
                    ex);
        }

        if (!reviews.isEmpty()) {
            // Load all images in one query instead of opening a connection per review.
            Map<Integer, ProductReview> byId = new HashMap<>();
            for (ProductReview review : reviews) {
                byId.put(review.getReviewId(), review);
            }
            String imageSql = "SELECT ri.review_id, ri.image_url "
                    + "FROM dbo.REVIEW_IMAGES ri, dbo.PRODUCT_REVIEW pr, "
                    + "dbo.PRODUCT_SKU s, dbo.PRODUCT_VARIANT v "
                    + "WHERE ri.review_id = pr.review_id AND pr.sku_id = s.sku_id "
                    + "AND s.variant_id = v.variant_id AND v.product_id = ? "
                    + "AND pr.is_hidden = 0 ORDER BY ri.review_id, ri.image_id";
            try (Connection conn = getConnection();
                 PreparedStatement ps = conn.prepareStatement(imageSql)) {
                ps.setInt(1, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        ProductReview review = byId.get(rs.getInt("review_id"));
                        if (review != null) {
                            review.getImages().add(rs.getString("image_url"));
                        }
                    }
                }
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot load product review images", ex);
            }
        }

        return reviews;
    }

    // 17. Tính số sao trung bình
    public double getAverageRating(int skuId) {

        String sql = "SELECT AVG(CAST(rating AS FLOAT)) "
                + "AS average_rating "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WHERE sku_id = ? "
                + "AND is_hidden = 0";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getDouble("average_rating");
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy điểm đánh giá trung bình", ex);
        }

        return 0;
    }

    // 18. Đếm số lượng Review theo SKU
    public int countReviewsBySkuId(int skuId) {

        String sql = "SELECT COUNT(*) AS total "
                + "FROM dbo.PRODUCT_REVIEW "
                + "WHERE sku_id = ? "
                + "AND is_hidden = 0";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, skuId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("total");
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi đếm đánh giá theo SKU", ex);
        }

        return 0;
    }

    // 19. Đếm lượt mua sản phẩm
    public int getPurchaseCountByProductId(int productId) {

        String sql = "SELECT COALESCE(SUM(CAST(op.quantity AS BIGINT)), 0) "
                + "AS purchase_count "
                + "FROM dbo.ORDER_PRODUCT op, dbo.PRODUCT_SKU ps, "
                + "dbo.PRODUCT_VARIANT pv, dbo.[ORDER] o "
                + "WHERE op.sku_id = ps.sku_id "
                + "AND ps.variant_id = pv.variant_id "
                + "AND op.order_id = o.order_id "
                + "AND pv.product_id = ? "
                + "AND o.order_status = 'COMPLETED' AND o.payment_status = 'PAID'";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, productId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("purchase_count");
                }
            }

        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "Lỗi lấy lượt mua sản phẩm", ex);
        }

        return 0;
    }

    // 20. Chuyển dữ liệu ResultSet thành ProductReview
    private ProductReview mapReview(ResultSet rs)
            throws SQLException {

        ProductReview review = new ProductReview();

        review.setReviewId(rs.getInt("review_id"));
        review.setUserId(rs.getInt("user_id"));
        review.setOrderItemId(rs.getInt("order_item_id"));
        review.setSkuId(rs.getInt("sku_id"));
        review.setRating(rs.getInt("rating"));
        review.setComment(rs.getString("comment"));
        review.setCreatedAt(rs.getTimestamp("created_at"));

        return review;
    }

    // 21. Lấy Review theo Order Item ID và Account ID
    public ProductReview getReviewByOrderItemIdAndUserId(
            int orderItemId, int userId) {

        ProductReview review = null;

        String sql = REVIEW_SELECT
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c, "
                + "dbo.ORDER_PRODUCT op, dbo.[ORDER] o "
                + "WHERE pr.customer_id = c.customer_id "
                + "AND op.order_product_id = pr.order_product_id "
                + "AND o.order_id = op.order_id "
                + "AND pr.order_product_id = ? "
                + "AND c.account_id = ? "
                + "AND o.customer_id = c.customer_id";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, orderItemId);
            ps.setInt(2, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    review = mapReview(rs);
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể tải đánh giá sản phẩm", ex);
        }

        if (review != null) {
            review.setImages(
                    getReviewImages(review.getReviewId()));
        }

        return review;
    }

    // 22. Đếm số đánh giá trong 10 phút gần nhất
    public int countRecentReviews(int userId) {

        String sql = "SELECT COUNT(*) AS total "
                + "FROM dbo.PRODUCT_REVIEW pr, dbo.CUSTOMER c "
                + "WHERE pr.customer_id = c.customer_id "
                + "AND c.account_id = ? "
                + "AND pr.created_at >= DATEADD(MINUTE, -10, DATEADD(HOUR, 7, SYSUTCDATETIME()))";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("total");
                }
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Không thể kiểm tra tần suất đánh giá", ex);
        }

        return 0;
    }
}
