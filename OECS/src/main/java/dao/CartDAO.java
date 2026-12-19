package dao;

import db.DBContext;
import model.CartProduct;
import service.VariantTitleFormatter;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

public class CartDAO {

    // SQL dùng chung với OrderDAO
    static final String VARIANT_LABEL_SQL =
            "(SELECT STRING_AGG("
            + "CAST(CONCAT(a.attribute_name, N': ', "
            + "CASE "
            + "WHEN av.text_value IS NOT NULL THEN av.text_value "
            + "WHEN av.numeric_value IS NOT NULL "
            + "THEN CONCAT(av.numeric_value, N' ', COALESCE(a.unit, N'')) "
            + "WHEN av.boolean_value = 1 THEN N'Có' "
            + "ELSE N'Không' END) AS NVARCHAR(MAX)), N' | ') "
            + "WITHIN GROUP (ORDER BY av.attribute_id) "
            + "FROM dbo.VARIANT_ATTRIBUTE_VALUE av, dbo.ATTRIBUTE a "
            + "WHERE av.attribute_id = a.attribute_id "
            + "AND av.variant_id = v.variant_id) AS variant_label ";

    // SQL lấy danh sách sản phẩm trong giỏ hàng
    private static final String CART_SELECT =
            "SELECT ci.CART_PRODUCT_id, ci.customer_id, "
            + "ci.variant_id, v.product_id, ci.quantity, "
            + "p.product_name, "
            + "COALESCE((SELECT TOP (1) pi.image_url "
            + "FROM dbo.PRODUCT_IMAGES pi "
            + "WHERE pi.variant_id = v.variant_id "
            + "AND pi.product_id = p.product_id "
            + "ORDER BY pi.is_primary DESC, pi.display_order, pi.image_id), "
            + "p.image_url) AS image_url, "
            + "v.price, v.stock_quantity, "
            + "v.defective_quantity, "
            + "CASE WHEN v.is_active = 1 "
            + "AND p.is_active = 1 "
            + "AND p.is_archived = 0 "
            + "AND c.is_active = 1 "
            + "AND b.is_active = 1 "
            + "AND EXISTS (SELECT 1 "
            + "FROM dbo.PRODUCT_SKU s "
            + "WHERE s.variant_id = v.variant_id "
            + "AND s.is_active = 1) "
            + "THEN 1 ELSE 0 END AS is_active "
            + "FROM dbo.CART_PRODUCT ci, dbo.PRODUCT_VARIANT v, "
            + "dbo.PRODUCT p, dbo.CATEGORY c, dbo.BRAND b "
            + "WHERE ci.variant_id = v.variant_id "
            + "AND v.product_id = p.product_id "
            + "AND p.category_id = c.category_id "
            + "AND p.brand_id = b.brand_id ";

    // 1. Kết nối Database
    private Connection getConnection() throws SQLException {

        Connection conn = new DBContext().getConnection();

        if (conn == null || conn.isClosed()) {

            throw new SQLException(
                    "Không thể kết nối database.");
        }

        return conn;
    }

    // 2. Chuyển ResultSet thành CartProduct
    private CartProduct mapCartProduct(ResultSet rs)
            throws SQLException {

        CartProduct item = new CartProduct();

        item.setCartItemId(rs.getInt("CART_PRODUCT_id"));
        item.setCustomerId(rs.getInt("customer_id"));
        item.setVariantId(rs.getInt("variant_id"));
        item.setProductId(rs.getInt("product_id"));
        item.setProductName(rs.getString("product_name"));
        item.setPriceAmount(rs.getBigDecimal("price"));
        item.setQuantity(rs.getInt("quantity"));
        item.setStockQuantity(rs.getInt("stock_quantity"));
        item.setReservedQuantity(0);
        item.setDefectiveQuantity(rs.getInt("defective_quantity"));
        item.setImageUrl(rs.getString("image_url"));
        item.setActive(rs.getBoolean("is_active"));

        return item;
    }

    // 3. Lấy tên phiên bản sản phẩm
    private void loadVariantLabels(
            Connection conn,
            int customerId,
            List<CartProduct> items) throws SQLException {

        if (!items.isEmpty()) {

            String sql = "SELECT ci.variant_id, "
                    + "a.attribute_name, a.unit, "
                    + "av.text_value, av.numeric_value, av.boolean_value "
                    + "FROM dbo.CART_PRODUCT ci, "
                    + "dbo.VARIANT_ATTRIBUTE_VALUE av, dbo.ATTRIBUTE a "
                    + "WHERE ci.variant_id = av.variant_id "
                    + "AND av.attribute_id = a.attribute_id "
                    + "AND ci.customer_id = ? "
                    + "ORDER BY ci.variant_id, av.attribute_id";

            Map<Integer, StringJoiner> labels = new HashMap<>();

            try (PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, customerId);

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        int variantId = rs.getInt("variant_id");

                        String value = rs.getString("text_value");

                        if (value == null) {

                            BigDecimal number =
                                    rs.getBigDecimal("numeric_value");

                            if (number != null) {

                                String unit = rs.getString("unit");

                                value = number.toPlainString() + " "
                                        + (unit == null ? "" : unit);

                            } else {

                                value = rs.getBoolean("boolean_value")
                                        ? "Có" : "Không";
                            }
                        }

                        StringJoiner label = labels.get(variantId);

                        if (label == null) {

                            label = new StringJoiner(" | ");

                            labels.put(variantId, label);
                        }

                        label.add(rs.getString("attribute_name")
                                + ": " + value);
                    }
                }
            }

            for (CartProduct item : items) {

                StringJoiner label =
                        labels.get(item.getVariantId());

                item.setVariantLabel(
                        label == null
                                ? "Phiên bản tiêu chuẩn"
                                : label.toString());
            }
        }
    }

    // 4. View Shopping Cart
    public List<CartProduct> getCartItems(int customerId) {

        List<CartProduct> items = new ArrayList<>();

        if (customerId <= 0) {
            return items;
        }

        String sql = CART_SELECT
                + "AND ci.customer_id = ? "
                + "ORDER BY ci.CART_PRODUCT_id DESC";

        try (Connection conn = getConnection()) {

            try (PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, customerId);

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        items.add(mapCartProduct(rs));
                    }
                }
            }

            loadVariantLabels(conn, customerId, items);

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể tải giỏ hàng.", e);
        }

        return items;
    }

    /**
     * UC-8.1 selects items from the customer's cart and prepares the checkout title and color.
     * Preserves the original product name and variant label for the cart view.
     *
     * @param customerId the owner of the cart
     * @param itemIds the cart item IDs selected for checkout
     * @return matching items in cart order
     */
    public List<CartProduct> getCartItemsByIds(
            int customerId, List<Integer> itemIds) {

        List<CartProduct> result = new ArrayList<>();

        if (customerId <= 0
                || itemIds == null
                || itemIds.isEmpty()) {

            return result;
        }

        Set<Integer> selected = new HashSet<>(itemIds);

        for (CartProduct item : getCartItems(customerId)) {

            if (selected.contains(item.getCartItemId())) {
                Map<String, String> display = VariantTitleFormatter.formatOrderItem(
                        item.getProductName(), item.getVariantLabel());
                item.setDisplayName(display.get("displayName"));
                item.setColor(display.get("color"));
                result.add(item);
            }
        }

        return result;
    }

    // 6. Kiểm tra số lượng tồn kho
    private int lockAvailableStock(
            Connection conn, int variantId)
            throws SQLException {

        String sql = "SELECT v.stock_quantity "
                + "- v.defective_quantity AS available_quantity "
                + "FROM dbo.PRODUCT_VARIANT v WITH (UPDLOCK, HOLDLOCK), "
                + "dbo.PRODUCT p, dbo.CATEGORY c, dbo.BRAND b "
                + "WHERE v.product_id = p.product_id "
                + "AND p.category_id = c.category_id "
                + "AND p.brand_id = b.brand_id "
                + "AND v.variant_id = ? "
                + "AND v.is_active = 1 "
                + "AND p.is_active = 1 "
                + "AND p.is_archived = 0 "
                + "AND c.is_active = 1 "
                + "AND b.is_active = 1 "
                + "AND EXISTS (SELECT 1 "
                + "FROM dbo.PRODUCT_SKU s "
                + "WHERE s.variant_id = v.variant_id "
                + "AND s.is_active = 1)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, variantId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt("available_quantity");
                }

                return -1;
            }
        }
    }

    // 7. Add To Cart
    public boolean addToCart(
            int customerId, int variantId, int quantity) {

        if (customerId <= 0
                || variantId <= 0
                || quantity <= 0) {

            return false;
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int available =
                        lockAvailableStock(conn, variantId);

                if (available < quantity) {

                    conn.rollback();

                    return false;
                }

                int cartItemId = 0;

                int oldQuantity = 0;

                // Kiểm tra sản phẩm có trong giỏ chưa
                String findSql = "SELECT CART_PRODUCT_id, quantity "
                        + "FROM dbo.CART_PRODUCT "
                        + "WITH (UPDLOCK, HOLDLOCK) "
                        + "WHERE customer_id = ? "
                        + "AND variant_id = ?";

                try (PreparedStatement ps =
                        conn.prepareStatement(findSql)) {

                    ps.setInt(1, customerId);
                    ps.setInt(2, variantId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (rs.next()) {

                            cartItemId =
                                    rs.getInt("CART_PRODUCT_id");

                            oldQuantity = rs.getInt("quantity");
                        }
                    }
                }

                long newQuantity = (long) oldQuantity + quantity;

                if (newQuantity > available) {

                    conn.rollback();

                    return false;
                }

                // Sản phẩm đã tồn tại
                if (cartItemId > 0) {

                    String sql = "UPDATE dbo.CART_PRODUCT "
                            + "SET quantity = ?, "
                            + "updated_at = SYSDATETIME() "
                            + "WHERE CART_PRODUCT_id = ? "
                            + "AND customer_id = ?";

                    try (PreparedStatement ps =
                            conn.prepareStatement(sql)) {

                        ps.setInt(1, (int) newQuantity);
                        ps.setInt(2, cartItemId);
                        ps.setInt(3, customerId);

                        if (ps.executeUpdate() != 1) {

                            conn.rollback();

                            return false;
                        }
                    }

                // Sản phẩm chưa tồn tại
                } else {

                    String sql = "INSERT INTO dbo.CART_PRODUCT "
                            + "(customer_id, variant_id, quantity) "
                            + "VALUES (?, ?, ?)";

                    try (PreparedStatement ps =
                            conn.prepareStatement(sql)) {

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

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể thêm sản phẩm vào giỏ hàng.", e);
        }
    }

    // 8. Update Cart Quantity
    public boolean updateQuantity(
            int cartItemId, int customerId, int quantity) {

        if (cartItemId <= 0
                || customerId <= 0
                || quantity <= 0) {

            return false;
        }

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                String findSql = "SELECT variant_id "
                        + "FROM dbo.CART_PRODUCT "
                        + "WHERE CART_PRODUCT_id = ? "
                        + "AND customer_id = ?";

                int variantId;

                try (PreparedStatement ps =
                        conn.prepareStatement(findSql)) {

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

                // Kiểm tra tồn kho
                int available =
                        lockAvailableStock(conn, variantId);

                if (quantity > available) {

                    conn.rollback();

                    return false;
                }

                // Cập nhật số lượng
                String sql = "UPDATE dbo.CART_PRODUCT "
                        + "SET quantity = ?, "
                        + "updated_at = SYSDATETIME() "
                        + "WHERE CART_PRODUCT_id = ? "
                        + "AND customer_id = ? "
                        + "AND variant_id = ?";

                try (PreparedStatement ps =
                        conn.prepareStatement(sql)) {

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

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể cập nhật giỏ hàng.", e);
        }
    }

    // 9. Remove Cart Item
    public boolean deleteCartItem(
            int cartItemId, int customerId) {

        if (cartItemId <= 0 || customerId <= 0) {
            return false;
        }

        String sql = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE CART_PRODUCT_id = ? "
                + "AND customer_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, cartItemId);
            ps.setInt(2, customerId);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể xóa sản phẩm khỏi giỏ.", e);
        }
    }

    // 10. Remove Selected Cart Items
    public boolean deleteSelectedCartItems(
            int customerId, List<Integer> itemIds) {

        if (customerId <= 0
                || itemIds == null
                || itemIds.isEmpty()) {

            return false;
        }

        String sql = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE CART_PRODUCT_id = ? "
                + "AND customer_id = ?";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try (PreparedStatement ps =
                    conn.prepareStatement(sql)) {

                Set<Integer> seen = new HashSet<>();

                for (Integer id : itemIds) {

                    if (id == null || id <= 0 || !seen.add(id)) {

                        conn.rollback();

                        return false;
                    }

                    ps.setInt(1, id);
                    ps.setInt(2, customerId);

                    if (ps.executeUpdate() != 1) {

                        conn.rollback();

                        return false;
                    }
                }

                conn.commit();

                return true;

            } catch (SQLException | RuntimeException e) {

                rollback(conn, e);

                throw e;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể xóa những sản phẩm đã chọn.", e);
        }
    }

    // 11. Clear Cart
    public boolean clearCart(int customerId) {

        if (customerId <= 0) {
            return false;
        }

        String sql = "DELETE FROM dbo.CART_PRODUCT "
                + "WHERE customer_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, customerId);

            ps.executeUpdate();

            return true;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể xóa toàn bộ giỏ hàng.", e);
        }
    }

    // 12. Tính tổng tiền
    public BigDecimal calculateTotal(List<CartProduct> items) {

        BigDecimal total = BigDecimal.ZERO;

        for (CartProduct item : items) {

            total = total.add(item.getSubtotal());
        }

        return total;
    }

    // 13. Tính tổng tiền giỏ hàng
    public double getCartTotal(int customerId) {

        return calculateTotal(
                getCartItems(customerId)).doubleValue();
    }

    // 14. Tính tổng tiền các sản phẩm được chọn
    public double getCartTotalByIds(
            int customerId, List<Integer> itemIds) {

        return calculateTotal(
                getCartItemsByIds(customerId, itemIds))
                .doubleValue();
    }

    // 15. Lấy Customer ID từ Account ID
    @Deprecated
    public int getCartIdByUserId(int accountId) {

        String sql = "SELECT customer_id "
                + "FROM dbo.CUSTOMER "
                + "WHERE account_id = ?";

        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return rs.getInt("customer_id");
                }

                return -1;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Không thể tìm khách hàng.", e);
        }
    }

    // 16. Rollback khi xảy ra lỗi
    private void rollback(Connection conn, Throwable cause) {

        try {

            conn.rollback();

        } catch (SQLException e) {

            cause.addSuppressed(e);
        }
    }
}