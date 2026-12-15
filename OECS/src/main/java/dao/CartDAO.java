package dao;

import db.DBContext;
import model.CartItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CartDAO {
    private static final String CART_SELECT
            = "SELECT ci.CART_PRODUCT_id, "
            + "ci.customer_id, "
            + "ci.variant_id, "
            + "v.product_id, "
            + "ci.quantity, "
            + "p.product_name, "
            + "v.price, "
            + "v.stock_quantity, "
            + "v.reserved_quantity, "
            + "CASE WHEN v.is_active = 1 "
            + "AND p.is_active = 1 "
            + "AND c.is_active = 1 "
            + "AND b.is_active = 1 "
            + "AND EXISTS ( "
            + "    SELECT 1 FROM dbo.PRODUCT_SKU s "
            + "    WHERE s.variant_id = v.variant_id "
            + "    AND s.is_active = 1 "
            + ") THEN 1 ELSE 0 END AS is_active, "
            + "COALESCE(( "
    // Shared by cart and order history. Both queries use v for PRODUCT_VARIANT.
    static final String VARIANT_LABEL_SQL =
            "( "
            + "    SELECT STRING_AGG( "
            + "        CAST(CONCAT( "
            + "            a.attribute_name, N': ', "
            + "            CASE "
            + "                WHEN av.text_value IS NOT NULL "
            + "                    THEN av.text_value "
            + "                WHEN av.numeric_value IS NOT NULL "
            + "                    THEN CONCAT( "
            + "                        av.numeric_value, N' ', "
            + "                        COALESCE(a.unit, N'') "
            + "                    ) "
            + "                WHEN av.boolean_value = 1 "
            + "                    THEN N'Có' "
            + "                ELSE N'Không' "
            + "            END "
            + "        ) AS NVARCHAR(MAX)), N' | ' "
            + "    ) WITHIN GROUP "
            + "        (ORDER BY av.attribute_id) "
            + "    FROM dbo.VARIANT_ATTRIBUTE_VALUE av "
            + "    INNER JOIN dbo.ATTRIBUTE a "
            + "    ON av.attribute_id = a.attribute_id "
            + "    WHERE av.variant_id = v.variant_id "
            + "), N'Phiên bản tiêu chuẩn') AS variant_label "
            + ") AS variant_label ";

    private static final String CART_SELECT
            = "SELECT ci.CART_PRODUCT_id, "
            + "ci.customer_id, "
            + "ci.variant_id, "
            + "v.product_id, "
            + "ci.quantity, "
            + "p.product_name, "
            + "COALESCE((SELECT TOP (1) pi.image_url FROM dbo.PRODUCT_IMAGES pi "
            + "          WHERE pi.variant_id = v.variant_id AND pi.product_id = p.product_id "
            + "          ORDER BY pi.is_primary DESC, pi.display_order, pi.image_id), "
            + "         p.image_url) AS image_url, "
            + "v.price, "
            + "v.stock_quantity, "
            + "v.reserved_quantity, "

            + "CASE WHEN v.is_active = 1 "
            + "AND p.is_active = 1 "
            + "AND c.is_active = 1 "
            + "AND b.is_active = 1 "
            + "AND EXISTS ( "
            + "    SELECT 1 FROM dbo.PRODUCT_SKU s "
            + "    WHERE s.variant_id = v.variant_id "
            + "    AND s.is_active = 1 "
            + ") THEN 1 ELSE 0 END AS is_active, "

            + VARIANT_LABEL_SQL
            + "FROM dbo.CART_PRODUCT ci "
            + "INNER JOIN dbo.PRODUCT_VARIANT v "
            + "ON ci.variant_id = v.variant_id "
            + "INNER JOIN dbo.PRODUCT p "
            + "ON v.product_id = p.product_id "
            + "INNER JOIN dbo.CATEGORY c "
            + "ON p.category_id = c.category_id "
            + "INNER JOIN dbo.BRAND b "
            + "ON p.brand_id = b.brand_id ";

    // =========================================
    // 1. DATABASE CONNECTION
    // =========================================
    private Connection getConnection()
            throws SQLException {

        Connection conn = new DBContext().getConnection();

        if (conn == null || conn.isClosed()) {
            throw new SQLException(
                    "Không thể kết nối database."
            );
        }

        return conn;
    }

    // =========================================
    // 2. MAP CART ITEM
    // =========================================
    private CartItem mapCartItem(ResultSet rs)
            throws SQLException {

        CartItem item = new CartItem();

        item.setCartItemId(
                rs.getInt("CART_PRODUCT_id")
        );

        item.setCustomerId(
                rs.getInt("customer_id")
        );

        item.setVariantId(
                rs.getInt("variant_id")
        );

        item.setProductId(
                rs.getInt("product_id")
        );

        item.setProductName(
                rs.getString("product_name")
        );

        item.setImageUrl(rs.getString("image_url"));

        item.setVariantLabel(
                rs.getString("variant_label")
        );

        item.setPriceAmount(
                rs.getBigDecimal("price")
        );

        item.setQuantity(
                rs.getInt("quantity")
        );

        item.setStockQuantity(
                rs.getInt("stock_quantity")
        );

        item.setReservedQuantity(
                rs.getInt("reserved_quantity")
        );

        item.setActive(
                rs.getBoolean("is_active")
        );

        return item;
    }

    // =========================================
    // 3. GET CART ITEMS
    // =========================================
    public List<CartItem> getCartItems(int customerId) {

        List<CartItem> items = new ArrayList<>();

        if (customerId <= 0) {
            return items;
        }

        String sql = CART_SELECT
                + "WHERE ci.customer_id = ? "
                + "ORDER BY ci.CART_PRODUCT_id DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    items.add(mapCartItem(rs));
                }
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tải giỏ hàng.",
                    ex
            );
        }

        return items;
    }

    // =========================================
    // 4. GET SELECTED CART ITEMS
    // =========================================
    public List<CartItem> getCartItemsByIds(
            int customerId,
            List<Integer> itemIds) {

        List<CartItem> result = new ArrayList<>();

        if (itemIds == null || itemIds.isEmpty()) {
            return result;
        }

        Set<Integer> selectedIds
                = new HashSet<>(itemIds);

        for (CartItem item : getCartItems(customerId)) {

            if (selectedIds.contains(
                    item.getCartItemId())) {

                result.add(item);
            }
        }

        return result;
    }

    // =========================================
    // 5. GET AVAILABLE STOCK WITH LOCK
    // =========================================
    private int lockAvailableStock(
            Connection conn,
            int variantId)
            throws SQLException {

        String sql
                = "SELECT v.stock_quantity "
                + "- v.reserved_quantity "
                + "AS available_quantity "
                + "FROM dbo.PRODUCT_VARIANT v "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "INNER JOIN dbo.PRODUCT p "
                + "ON v.product_id = p.product_id "
                + "INNER JOIN dbo.CATEGORY c "
                + "ON p.category_id = c.category_id "
                + "INNER JOIN dbo.BRAND b "
                + "ON p.brand_id = b.brand_id "
                + "WHERE v.variant_id = ? "
                + "AND v.is_active = 1 "
                + "AND p.is_active = 1 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
                + "AND EXISTS ( "
                + "    SELECT 1 FROM dbo.PRODUCT_SKU s "
                + "    WHERE s.variant_id = v.variant_id "
                + "    AND s.is_active = 1 "
                + ")";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt("available_quantity")
                        : -1;
            }
        }
    }

    // =========================================
    // 6. ADD TO CART
    // =========================================
    public boolean addToCart(
            int customerId,
            int variantId,
            int quantity) {

        if (customerId <= 0
                || variantId <= 0
                || quantity <= 0) {

            return false;
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int available = lockAvailableStock(
                        conn,
                        variantId
                );

                if (available < quantity) {

                    conn.rollback();
                    return false;
                }

                int cartItemId = 0;
                int currentQuantity = 0;

                String findSql
                        = "SELECT CART_PRODUCT_id, quantity "
                        + "FROM dbo.CART_PRODUCT "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE customer_id = ? "
                        + "AND variant_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(findSql)) {

                    ps.setInt(1, customerId);
                    ps.setInt(2, variantId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (rs.next()) {

                            cartItemId
                                    = rs.getInt("CART_PRODUCT_id");

                            currentQuantity
                                    = rs.getInt("quantity");
                        }
                    }
                }

                long newQuantity
                        = (long) currentQuantity + quantity;

                if (newQuantity > available) {

                    conn.rollback();
                    return false;
                }

                if (cartItemId > 0) {

                    String updateSql
                            = "UPDATE dbo.CART_PRODUCT "
                            + "SET quantity = ?, "
                            + "updated_at = SYSDATETIME() "
                            + "WHERE CART_PRODUCT_id = ? "
                            + "AND customer_id = ?";

                    try (PreparedStatement ps
                            = conn.prepareStatement(updateSql)) {

                        ps.setInt(1, (int) newQuantity);
                        ps.setInt(2, cartItemId);
                        ps.setInt(3, customerId);

                        if (ps.executeUpdate() != 1) {
                            conn.rollback();
                            return false;
                        }
                    }

                } else {

                    String insertSql
                            = "INSERT INTO dbo.CART_PRODUCT "
                            + "(customer_id, variant_id, quantity) "
                            + "VALUES (?, ?, ?)";

                    try (PreparedStatement ps
                            = conn.prepareStatement(insertSql)) {

                        ps.setInt(1, customerId);
                        ps.setInt(2, variantId);
                        ps.setInt(3, quantity);

                        if (ps.executeUpdate() != 1) {
                            conn.rollback();
                            return false;
                        }
                    }
                }

                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể thêm sản phẩm vào giỏ hàng.",
                    ex
            );
        }
    }

    // =========================================
    // 7. UPDATE QUANTITY
    // =========================================
    public boolean updateQuantity(
            int cartItemId,
            int customerId,
            int quantity) {

        if (cartItemId <= 0
                || customerId <= 0
                || quantity <= 0) {

            return false;
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int variantId;

                String findSql
                        = "SELECT variant_id "
                        + "FROM dbo.CART_PRODUCT "
                        + "WHERE CART_PRODUCT_id = ? "
                        + "AND customer_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(findSql)) {

                    ps.setInt(1, cartItemId);
                    ps.setInt(2, customerId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {

                            conn.rollback();
                            return false;
                        }

                        variantId = rs.getInt("variant_id");
                    }
                }

                int available = lockAvailableStock(
                        conn,
                        variantId
                );

                if (quantity > available) {

                    conn.rollback();
                    return false;
                }

                String sql
                        = "UPDATE dbo.CART_PRODUCT "
                        + "SET quantity = ?, "
                        + "updated_at = SYSDATETIME() "
                        + "WHERE CART_PRODUCT_id = ? "
                        + "AND customer_id = ? "
                        + "AND variant_id = ?";

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setInt(1, quantity);
                    ps.setInt(2, cartItemId);
                    ps.setInt(3, customerId);
                    ps.setInt(4, variantId);

                    if (ps.executeUpdate() != 1) {

                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                rollback(conn, ex);
                throw ex;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể cập nhật giỏ hàng.",
                    ex
            );
        }
    }

    // =========================================
    // 8. DELETE CART ITEM
    // =========================================
    public boolean deleteCartItem(
            int cartItemId,
            int customerId) {

        String sql
                = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE CART_PRODUCT_id = ? "
                + "AND customer_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, cartItemId);
            ps.setInt(2, customerId);

            return ps.executeUpdate() == 1;

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể xóa sản phẩm khỏi giỏ.",
                    ex
            );
        }
    }

    // Xoa nhieu san pham trong gio hang
    public boolean deleteSelectedCartItems(
            int customerId,
            List<Integer> itemIds) {

        // Kiem tra du lieu
        if (customerId <= 0
                || itemIds == null
                || itemIds.isEmpty()) {

            return false;
        }

        // Chi xoa san pham thuoc Customer dang dang nhap
        String sql = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE CART_PRODUCT_id = ? "
                + "AND customer_id = ?";

        try (Connection conn = getConnection()) {

            // Bat dau transaction
            conn.setAutoCommit(false);

            try (PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                Set<Integer> seen = new HashSet<>();

                // Xoa tung san pham duoc chon
                for (Integer id : itemIds) {

                    // Kiem tra ID
                    if (id == null
                            || id <= 0
                            || !seen.add(id)) {

                        conn.rollback();
                        return false;
                    }

                    ps.setInt(1, id);
                    ps.setInt(2, customerId);

                    int rows = ps.executeUpdate();

                    // San pham khong ton tai
                    // hoac khong thuoc Customer
                    if (rows != 1) {

                        conn.rollback();
                        return false;
                    }
                }

                // Tat ca deu thanh cong thi luu
                conn.commit();

                return true;

            } catch (SQLException | RuntimeException ex) {

                // Co loi thi huy tat ca thay doi
                conn.rollback();
                throw ex;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể xóa những sản phẩm đã chọn.",
                    ex
            );
        }
    }
    
    // =========================================
    // 9. CLEAR CART
    // =========================================

    public boolean clearCart(int customerId) {

        if (customerId <= 0) {
            return false;
        }

        String sql
                = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE customer_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);
            ps.executeUpdate();

            return true;

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể xóa toàn bộ giỏ hàng.",
                    ex
            );
        }
    }

    // =========================================
    // 10. CALCULATE CART TOTAL
    // =========================================
    public BigDecimal calculateTotal(
            List<CartItem> items) {

        BigDecimal total = BigDecimal.ZERO;

        for (CartItem item : items) {

            total = total.add(
                    item.getSubtotal()
            );
        }

        return total;
    }

    public double getCartTotal(int customerId) {

        return calculateTotal(
                getCartItems(customerId)
        ).doubleValue();
    }

    public double getCartTotalByIds(
            int customerId,
            List<Integer> itemIds) {

        return calculateTotal(
                getCartItemsByIds(customerId, itemIds)
        ).doubleValue();
    }

    // =========================================
    // 11. TEMPORARY CHECKOUT COMPATIBILITY
    // =========================================
    @Deprecated
    public int getCartIdByUserId(int accountId) {

        // DB mới không còn cart_id.
        // Chỉ dùng tạm cho lời gọi đọc giỏ hàng
        // trong CheckoutServlet cũ.
        // Giá trị trả về thực tế là customer_id.
        String sql
                = "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + "WHERE account_id = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? rs.getInt("customer_id")
                        : -1;
            }

        } catch (SQLException ex) {

            throw new IllegalStateException(
                    "Không thể tìm khách hàng.",
                    ex
            );
        }
    }

    // =========================================
    // 12. ROLLBACK
    // =========================================
    private void rollback(
            Connection conn,
            Throwable cause) {

        try {

            conn.rollback();

        } catch (SQLException ex) {

            cause.addSuppressed(ex);
        }
    }
}
