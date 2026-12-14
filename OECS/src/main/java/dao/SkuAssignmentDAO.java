package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

// UC-16.4 / BR-16. No independent approval, commit, stock change or notification.
public final class SkuAssignmentDAO extends DBContext {
    public static final class Group {
        private final int variantId;
        private final String name;
        private final BigDecimal price;
        private final int stock, reserved;
        private int quantity;
        private final Map<Integer, Integer> lines = new LinkedHashMap<>();
        private final Map<Integer, String> choices = new LinkedHashMap<>();

        private Group(ResultSet rs) throws SQLException {
            variantId = rs.getInt("variant_id");
            name = rs.getString("product_name_snapshot");
            price = rs.getBigDecimal("price");
            stock = rs.getInt("stock_quantity");
            reserved = rs.getInt("reserved_quantity");
        }
        public int getVariantId() { return variantId; }
        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public Map<Integer,String> getChoices() { return Collections.unmodifiableMap(choices); }
        public boolean isReady() {
            return quantity > 0 && stock >= quantity && reserved >= quantity && choices.size() >= quantity;
        }
    }

    public List<Group> preview(int actorAccountId, int orderId) throws SQLException {
        try (Connection c = getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối Database.");
            return load(c, actorAccountId, orderId, false);
        }
    }

    // Caller must roll back on any failure, including later steps of advanceOrder.
    public void assign(Connection c, int actorAccountId, int orderId, String[] selected)
            throws SQLException {
        if (c == null || c.getAutoCommit()) {
            throw new SQLException("Gán SKU phải nằm trong transaction duyệt đơn.");
        }
        if (selected == null || selected.length == 0) {
            throw new IllegalArgumentException("Hãy chọn SKU cho từng sản phẩm.");
        }
        List<Group> groups = load(c, actorAccountId, orderId, true);
        Map<Integer, Set<Integer>> picks = new HashMap<>();
        Set<Integer> seen = new HashSet<>();
        for (String input : selected) {
            if (input == null || !input.matches("[1-9][0-9]{0,9}:[1-9][0-9]{0,9}")) {
                throw new IllegalArgumentException("Dữ liệu gán SKU không hợp lệ.");
            }
            String[] pair = input.split(":");
            int variant, id;
            try {
                variant = Integer.parseInt(pair[0]);
                id = Integer.parseInt(pair[1]);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Mã biến thể hoặc SKU không hợp lệ.", ex);
            }
            if (!seen.add(id)) throw new IllegalArgumentException("Không được gán trùng SKU.");
            picks.computeIfAbsent(variant, k -> new TreeSet<>()).add(id);
        }
        if (picks.size() != groups.size()) throw new IllegalArgumentException("Danh sách biến thể đã thay đổi.");
        for (Group g : groups) {
            Set<Integer> ids = picks.get(g.variantId);
            if (!g.isReady() || ids == null || ids.size() != g.quantity || !g.choices.keySet().containsAll(ids)) {
                throw new IllegalArgumentException("Kiểm tra lại số lượng và SKU khả dụng của biến thể #" + g.variantId);
            }
        }
        for (Group g : groups) save(c, orderId, g, picks.get(g.variantId));
    }

    private List<Group> load(Connection c, int actor, int orderId, boolean lock) throws SQLException {
        if (actor <= 0 || orderId <= 0) throw new IllegalArgumentException("Tài khoản hoặc đơn hàng không hợp lệ.");
        new OrderWorkflowDAO().requireStaffEmployeeId(c, actor);
        String update = lock ? " WITH (UPDLOCK,HOLDLOCK) " : " ";
        String hold = lock ? " WITH (HOLDLOCK) " : " ";
        String eligible = "SELECT 1 FROM dbo.[ORDER] o" + update
                + "WHERE o.order_id=? AND o.order_status='PENDING_CONFIRMATION' "
                + "AND ISNULL(o.cancel_request_status,'')<>'PENDING' AND o.stock_restored_at IS NULL "
                + "AND ((o.payment_method='COD' AND o.payment_status='UNPAID') "
                + "OR (o.payment_status='PAID' AND (o.total_amount=0 OR "
                + "(o.payment_method IN ('VNPAY','MOMO') AND EXISTS "
                + "(SELECT 1 FROM dbo.PAYMENT_TRANSACTION pt" + hold
                + "WHERE pt.order_id=o.order_id AND pt.status='SUCCESS' "
                + "AND pt.payment_method=o.payment_method AND pt.amount=o.total_amount)))))";
        try (PreparedStatement ps = c.prepareStatement(eligible)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Đơn chưa đủ điều kiện gán SKU. Kiểm tra trạng thái, thanh toán và yêu cầu hủy.");
            }
        }
        String sql = "SELECT op.order_product_id,op.sku_id,op.price,op.quantity,op.product_name_snapshot,"
                + "v.variant_id,v.stock_quantity,v.reserved_quantity FROM dbo.ORDER_PRODUCT op" + update
                + "JOIN dbo.PRODUCT_SKU currentSku" + hold + "ON currentSku.sku_id=op.sku_id "
                + "JOIN dbo.PRODUCT_VARIANT v" + update + "ON v.variant_id=currentSku.variant_id "
                + "WHERE op.order_id=? ORDER BY v.variant_id,op.order_product_id";
        Map<Integer, Group> byVariant = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int variant = rs.getInt("variant_id");
                    Group g = byVariant.get(variant);
                    if (g == null) {
                        g = new Group(rs);
                        byVariant.put(variant, g);
                    }
                    int qty = rs.getInt("quantity");
                    if (qty <= 0 || qty > Integer.MAX_VALUE - g.quantity
                            || g.price.compareTo(rs.getBigDecimal("price")) != 0
                            || !Objects.equals(g.name, rs.getString("product_name_snapshot"))) {
                        throw new IllegalArgumentException("Không thể tách dòng hàng có số lượng hoặc thông tin mua không đồng nhất.");
                    }
                    g.quantity += qty;
                    g.lines.put(rs.getInt("sku_id"), rs.getInt("order_product_id"));
                }
            }
        }
        if (byVariant.isEmpty()) throw new IllegalArgumentException("Đơn hàng không có sản phẩm.");
        // A pending row already has a mandatory sku_id. Exclude only this order.
        String options = "SELECT s.sku_id,s.sku_code FROM dbo.PRODUCT_SKU s" + update
                + "JOIN dbo.PRODUCT_VARIANT v" + hold + "ON v.variant_id=s.variant_id "
                + "JOIN dbo.PRODUCT p" + hold + "ON p.product_id=v.product_id "
                + "WHERE s.variant_id=? AND s.is_active=1 AND v.is_active=1 AND p.is_active=1 "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT otherLine" + hold
                + "JOIN dbo.[ORDER] otherOrder" + hold + "ON otherOrder.order_id=otherLine.order_id "
                + "WHERE otherLine.sku_id=s.sku_id AND otherLine.order_id<>? "
                + "AND otherOrder.order_status NOT IN ('CANCELLED','EXPIRED') "
                + "AND NOT (otherOrder.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
                + "AND otherLine.sku_code_snapshot IS NULL)) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.PRODUCT_REVIEW r" + hold + "WHERE r.sku_id=s.sku_id) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT t" + hold + "WHERE t.sku_id=s.sku_id) "
                + "ORDER BY s.sku_id";
        try (PreparedStatement ps = c.prepareStatement(options)) {
            for (Group g : byVariant.values()) {
                ps.setInt(1, g.variantId);
                ps.setInt(2, orderId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) g.choices.put(rs.getInt(1), rs.getString(2));
                }
            }
        }
        return new ArrayList<>(byVariant.values());
    }

    private void save(Connection c, int orderId, Group g, Set<Integer> selected) throws SQLException {
        // Retain existing line IDs. Reuse selected current IDs first to avoid transient UNIQUE collisions.
        Set<Integer> unused = new TreeSet<>(selected);
        unused.removeAll(g.lines.keySet());
        Iterator<Integer> extra = unused.iterator();
        String change = "UPDATE dbo.ORDER_PRODUCT SET sku_id=?,sku_code_snapshot=?,quantity=1 "
                + "WHERE order_id=? AND order_product_id=? AND sku_id=?";
        try (PreparedStatement ps = c.prepareStatement(change)) {
            for (Map.Entry<Integer,Integer> line : g.lines.entrySet()) {
                int id = selected.contains(line.getKey()) ? line.getKey() : extra.next();
                ps.setInt(1, id);
                ps.setString(2, g.choices.get(id));
                ps.setInt(3, orderId);
                ps.setInt(4, line.getValue());
                ps.setInt(5, line.getKey());
                if (ps.executeUpdate() != 1) throw new SQLException("Dòng hàng đã thay đổi.");
            }
        }
        if (!extra.hasNext()) return;
        String add = "INSERT INTO dbo.ORDER_PRODUCT "
                + "(order_id,sku_id,price,quantity,product_name_snapshot,sku_code_snapshot) VALUES (?,?,?,1,?,?)";
        try (PreparedStatement ps = c.prepareStatement(add)) {
            while (extra.hasNext()) {
                int id = extra.next();
                ps.setInt(1, orderId);
                ps.setInt(2, id);
                ps.setBigDecimal(3, g.price);
                ps.setNString(4, g.name);
                ps.setString(5, g.choices.get(id));
                if (ps.executeUpdate() != 1) throw new SQLException("Không thể gán đủ SKU.");
            }
        }
    }
}
