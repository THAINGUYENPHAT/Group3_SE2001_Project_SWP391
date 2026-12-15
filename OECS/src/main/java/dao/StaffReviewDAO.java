package dao;

import db.DBContext;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import model.Employee;

public class StaffReviewDAO extends DBContext {

    // =====================================================
    // 1. LẤY DANH SÁCH ĐÁNH GIÁ
    // =====================================================
    public List<Map<String, Object>> getAllReviewsForStaff()
            throws SQLException {

        List<Map<String, Object>> reviews
                = new ArrayList<>();

        Map<Integer, Map<String, Object>> byId
                = new LinkedHashMap<>();

        String sql
                = "SELECT pr.review_id, "
                + "c.account_id AS user_id, "
                + "pr.customer_id, "
                + "a.username AS reviewer_name, "
                + "pr.order_product_id AS order_item_id, "
                + "pr.sku_id, s.variant_id, "
                + "COALESCE(op.sku_code_snapshot, "
                + "s.sku_code) AS sku_code, "
                + "COALESCE(op.product_name_snapshot, "
                + "p.product_name) AS product_name, "
                + "pr.rating, pr.comment, "
                + "pr.created_at, pr.is_hidden "
                + "FROM dbo.PRODUCT_REVIEW pr "
                + "JOIN dbo.CUSTOMER c "
                + "ON c.customer_id = pr.customer_id "
                + "JOIN dbo.ACCOUNT a "
                + "ON a.account_id = c.account_id "
                + "JOIN dbo.ORDER_PRODUCT op "
                + "ON op.order_product_id = pr.order_product_id "
                + "AND op.sku_id = pr.sku_id "
                + "JOIN dbo.PRODUCT_SKU s "
                + "ON s.sku_id = pr.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v "
                + "ON v.variant_id = s.variant_id "
                + "JOIN dbo.PRODUCT p "
                + "ON p.product_id = v.product_id "
                + "ORDER BY pr.created_at DESC, "
                + "pr.review_id DESC";

        try (Connection conn = getConnection()) {

            if (conn == null) {

                throw new SQLException(
                        "Không kết nối được database.");
            }

            try (PreparedStatement ps
                    = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> review
                            = new HashMap<>();

                    int reviewId = rs.getInt("review_id");

                    review.put(
                            "reviewId", reviewId);

                    review.put(
                            "userId",
                            rs.getInt("user_id"));

                    review.put(
                            "customerId",
                            rs.getInt("customer_id"));

                    review.put(
                            "reviewerName",
                            rs.getString("reviewer_name"));

                    review.put(
                            "orderItemId",
                            rs.getInt("order_item_id"));

                    review.put(
                            "skuId",
                            rs.getInt("sku_id"));

                    review.put(
                            "variantId",
                            rs.getInt("variant_id"));

                    review.put(
                            "skuCode",
                            rs.getString("sku_code"));

                    review.put(
                            "productName",
                            rs.getString("product_name"));

                    review.put(
                            "rating",
                            rs.getInt("rating"));

                    review.put(
                            "comment",
                            rs.getString("comment"));

                    review.put(
                            "createdAt",
                            rs.getTimestamp("created_at"));

                    review.put(
                            "isHidden",
                            rs.getBoolean("is_hidden"));

                    review.put(
                            "images",
                            new ArrayList<String>());

                    reviews.add(review);

                    byId.put(reviewId, review);
                }
            }

            // Lấy danh sách hình ảnh đánh giá.
            String imageSql
                    = "SELECT review_id, image_url "
                    + "FROM dbo.REVIEW_IMAGES "
                    + "ORDER BY review_id, image_id";

            try (PreparedStatement ps
                    = conn.prepareStatement(imageSql); ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> review
                            = byId.get(
                                    rs.getInt("review_id"));

                    if (review != null) {

                        @SuppressWarnings("unchecked")
                        List<String> images
                                = (List<String>) review.get("images");

                        images.add(
                                rs.getString("image_url"));
                    }
                }
            }
        }

        return reviews;
    }

    // =====================================================
    // 2. ẨN / HIỆN ĐÁNH GIÁ
    // =====================================================
    public boolean setReviewHidden(
            int reviewId,
            boolean hidden,
            Employee admin,
            String ipAddress) throws SQLException {

        // 1. Kiem tra Admin
        if (reviewId <= 0
                || admin == null
                || !admin.isActive()
                || !admin.isAdmin()) {

            return false;
        }

        // 2. SQL an/hien Review
        String updateSql
                = "UPDATE dbo.PRODUCT_REVIEW "
                + "SET is_hidden = ? "
                + "WHERE review_id = ? "
                + "AND is_hidden = ?";

        // 3. SQL ghi lich su thao tac
        String auditSql
                = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, actor_identifier, "
                + "action, entity_type, entity_id, "
                + "description, ip_address) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = getConnection()) {

            if (conn == null) {
                throw new SQLException("Không kết nối được database.");
            }

            // Bat dau transaction
            conn.setAutoCommit(false);

            try {

                int affected;

                // 4. Cap nhat trang thai Review
                try (PreparedStatement ps
                        = conn.prepareStatement(updateSql)) {

                    ps.setBoolean(1, hidden);
                    ps.setInt(2, reviewId);
                    ps.setBoolean(3, !hidden);

                    affected = ps.executeUpdate();
                }

                // Review khong ton tai hoac da doi trang thai
                if (affected != 1) {

                    conn.rollback();
                    return false;
                }

                // 5. Lay thong tin Admin
                String identifier = admin.getEmail();

                if (identifier == null
                        || identifier.trim().isEmpty()) {

                    identifier = admin.getUsername();
                }

                // 6. Ghi vao AUDIT_LOG
                try (PreparedStatement ps
                        = conn.prepareStatement(auditSql)) {

                    ps.setInt(1, admin.getAccountId());

                    ps.setString(2, identifier);

                    ps.setString(
                            3,
                            hidden ? "HIDE_REVIEW" : "SHOW_REVIEW"
                    );

                    ps.setString(4, "PRODUCT_REVIEW");

                    ps.setLong(5, reviewId);

                    ps.setString(
                            6,
                            hidden
                                    ? "Admin đã ẩn đánh giá #" + reviewId
                                    : "Admin đã hiện lại đánh giá #" + reviewId
                    );

                    ps.setString(7, ipAddress);

                    if (ps.executeUpdate() != 1) {

                        throw new SQLException(
                                "Không thể ghi Audit Log cho Review."
                        );
                    }
                }

                // 7. Luu transaction
                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                conn.rollback();
                throw ex;

            } finally {

                conn.setAutoCommit(true);
            }
        }
    }
}
