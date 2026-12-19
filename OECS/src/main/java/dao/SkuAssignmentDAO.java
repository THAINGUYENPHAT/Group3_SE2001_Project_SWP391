package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public final class SkuAssignmentDAO {

    public static final class Group {
        private final int variantId;
        private final int productId;
        private final String name;
        private final BigDecimal price;
        private final int stock, reserved, defective;
        private int quantity;
        private String variantLabel;
        private final Map<Integer, Integer> lines = new LinkedHashMap<>();
        private final Map<Integer, String> choices = new LinkedHashMap<>();

        private Group(ResultSet rs) throws SQLException {
            variantId = rs.getInt("variant_id");
            productId = rs.getInt("product_id");
            name = rs.getString("product_name_snapshot");
            price = rs.getBigDecimal("price");
            stock = rs.getInt("stock_quantity");
            reserved = 0;
            defective = rs.getInt("defective_quantity");
        }
        public int getVariantId() { return variantId; }
        public int getProductId() { return productId; }
        public String getName() { return name; }
        public String getVariantLabel() {
            return variantLabel == null || variantLabel.isEmpty()
                    ? "Chưa có thông tin biến thể (ID #" + variantId + ")"
                    : variantLabel;
        }
        public int getQuantity() { return quantity; }
        public int getStock() { return stock; }
        public int getReserved() { return reserved; }
        public int getAvailableCount() { return choices.size(); }
        public boolean isStockShort() {
            return quantity > 0 && (stock - defective < quantity || choices.size() < quantity);
        }
        public Map<Integer,String> getChoices() { return Collections.unmodifiableMap(choices); }
        public boolean isReady() {
            return quantity > 0 && stock - defective >= quantity && choices.size() >= quantity;
        }
        public String getBlockReason() {
            if (quantity <= 0) return "Số lượng đặt hàng không hợp lệ.";
            if (stock - defective < quantity) return "Tồn kho sau khi trừ hàng lỗi không đủ " + quantity + " chiếc cần giao.";
            if (choices.size() < quantity) return "Chỉ còn " + choices.size() + " SKU vật lý khả dụng, cần " + quantity + ". Báo Admin kiểm tra và bổ sung SKU hoặc hàng trong kho.";
            return "";
        }
    }

    public List<Group> preview(int actorAccountId, int orderId) throws SQLException {
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối Database.");
            List<Group> groups = load(c, actorAccountId, orderId, false);
            loadVariantLabels(c, groups);
            return groups;
        }
    }

    // Display-only data: do not change the transactional SKU assignment flow.
    private void loadVariantLabels(Connection c, List<Group> groups)
            throws SQLException {
        String sql = "SELECT a.attribute_name, a.unit, "
                + "av.text_value, av.numeric_value, av.boolean_value "
                + "FROM dbo.VARIANT_ATTRIBUTE_VALUE av, dbo.ATTRIBUTE a "
                + "WHERE a.attribute_id = av.attribute_id "
                + "AND av.variant_id = ? "
                + "ORDER BY a.attribute_id";

        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (Group group : groups) {
                ps.setInt(1, group.variantId);
                StringJoiner label = new StringJoiner(" | ");

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String name = rs.getString("attribute_name");
                        String value = rs.getString("text_value");
                        BigDecimal number = rs.getBigDecimal("numeric_value");

                        if (value == null && number != null) {
                            value = number.stripTrailingZeros().toPlainString();
                            String unit = rs.getString("unit");
                            if (unit != null && !unit.trim().isEmpty()) {
                                value += " " + unit.trim();
                            }
                        } else if (value == null) {
                            boolean flag = rs.getBoolean("boolean_value");
                            if (!rs.wasNull()) {
                                value = flag ? "Có" : "Không";
                            }
                        }

                        if (name != null && !name.trim().isEmpty()
                                && value != null && !value.trim().isEmpty()) {
                            label.add(name.trim() + ": " + value.trim());
                        }
                    }
                }
                group.variantLabel = label.toString();
            }
        }
    }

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
            if (!g.isReady()) {
                throw new IllegalArgumentException(g.name + ": " + g.getBlockReason());
            }
            if (ids == null || ids.size() != g.quantity) {
                throw new IllegalArgumentException("Chọn đủ " + g.quantity + " mã SKU khác nhau cho " + g.name + ".");
            }
            if (!g.choices.keySet().containsAll(ids)) {
                throw new IllegalArgumentException("SKU đã chọn cho " + g.name
                        + " không còn khả dụng hoặc đã được gán cho đơn khác. Vui lòng chọn lại SKU.");
            }
        }
        for (Group g : groups) save(c, orderId, g, picks.get(g.variantId));
    }

    public void validateAssigned(int actorAccountId, int orderId) throws SQLException {
        if (actorAccountId <= 0 || orderId <= 0) throw new IllegalArgumentException("Tài khoản hoặc đơn hàng không hợp lệ.");
        try (Connection c = new DBContext().getConnection()) {
            if (c == null) throw new SQLException("Không có kết nối Database.");
            new OrderWorkflowDAO().requireOrderEmployeeId(c, actorAccountId);
            validateAssigned(c, orderId);
        }
    }

    // Phân biệt SKU bán lại với SKU đang gắn vào một đơn khác.
    // Đối chiếu đúng cặp đơn và SKU, chỉ công nhận lần nhập kho bán có chứng từ.
    static String returnedToStock(String line, String order) {
        return "(" + order + ".order_status='COMPLETED' AND EXISTS ("
                + "SELECT 1 FROM dbo.RETURN_REQUEST rr, dbo.RETURN_REQUEST_PRODUCT rp, "
                + "dbo.INVENTORY_MOVEMENT im "
                + "WHERE rp.request_id=rr.request_id AND im.movement_type IN ('RETURN_GOOD','RETURN_DEFECTIVE') "
                + "AND im.note=CONCAT(N'Dòng trả #',rp.request_product_id,N' | SKU #',rp.sku_id) "
                + "AND rr.order_id=" + line + ".order_id AND rp.sku_id=" + line + ".sku_id))";
    }

    public void validateAssigned(Connection c, int orderId) throws SQLException {
        String sql = "SELECT op.quantity, op.sku_code_snapshot, " +
                "CASE WHEN EXISTS (SELECT 1 FROM dbo.PRODUCT_SKU s WITH (HOLDLOCK) " +
                "WHERE s.sku_id=op.sku_id AND s.is_active=1 AND s.is_defective=0) THEN 1 ELSE 0 END AS usable_sku, "
                + "CASE WHEN EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT otherLine WITH (HOLDLOCK), "
                + "dbo.[ORDER] otherOrder WITH (HOLDLOCK) "
                + "WHERE otherOrder.order_id=otherLine.order_id "
                + "AND otherLine.sku_id=op.sku_id AND otherLine.order_id<>op.order_id "
                + "AND (otherOrder.order_status NOT IN ('CANCELLED','EXPIRED') OR (otherOrder.order_status='CANCELLED' AND otherOrder.stock_restored_at IS NULL AND otherLine.sku_code_snapshot IS NOT NULL)) "
                + "AND NOT (otherOrder.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
                + "AND otherLine.sku_code_snapshot IS NULL) "
                + "AND NOT " + returnedToStock("otherLine", "otherOrder") + ") THEN 1 ELSE 0 END AS used_elsewhere "
                + "FROM dbo.ORDER_PRODUCT op WITH (UPDLOCK,HOLDLOCK) WHERE op.order_id=?";
        boolean found = false;
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    found = true;
                    String code = rs.getString("sku_code_snapshot");
                    if (!rs.getBoolean("usable_sku") || rs.getInt("quantity") != 1 || code == null || code.trim().isEmpty() || rs.getBoolean("used_elsewhere")) {
                        throw new IllegalArgumentException("SKU vật lý của đơn chưa hợp lệ hoặc đang thuộc đơn khác. Cần kiểm tra lại trước khi đóng gói/giao hàng.");
                    }
                }
            }
        }
        if (!found) throw new IllegalArgumentException("Đơn hàng không có sản phẩm.");
    }

    List<Group> load(Connection c, int actor, int orderId, boolean lock) throws SQLException {
        if (actor <= 0 || orderId <= 0) throw new IllegalArgumentException("Tài khoản hoặc đơn hàng không hợp lệ.");
        new OrderWorkflowDAO().requireOrderEmployeeId(c, actor);
        String update = lock ? " WITH (UPDLOCK,HOLDLOCK) " : " ";
        String hold = lock ? " WITH (HOLDLOCK) " : " ";
        String eligible = "SELECT 1 FROM dbo.[ORDER] o" + update
                + "WHERE o.order_id=? AND o.order_status='PENDING_CONFIRMATION' "
                + "AND ISNULL(o.cancel_request_status,'')<>'PENDING' AND o.stock_restored_at IS NULL "
                + "AND ((o.payment_method='COD' AND o.payment_status='UNPAID') "
                + "OR (o.payment_status='PAID' AND (o.total_amount=0 OR "
                + "(o.payment_method='VNPAY' AND EXISTS "
                + "(SELECT 1 FROM dbo.PAYMENT_TRANSACTION pt" + hold
                + "WHERE pt.order_id=o.order_id AND pt.status='SUCCESS' "
                + "AND pt.payment_method=o.payment_method AND pt.amount=o.total_amount)))))";
        try (PreparedStatement ps = c.prepareStatement(eligible)) {
            ps.setInt(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Đơn chưa đủ điều kiện gán SKU. Kiểm tra trạng thái, thanh toán và yêu cầu hủy.");
            }
        }
        String sql = "SELECT op.order_product_id,op.sku_id,op.price,op.quantity,COALESCE(op.product_name_snapshot,p.product_name) AS product_name_snapshot,"
                + "p.product_id,v.variant_id,v.stock_quantity,v.defective_quantity "
                + "FROM dbo.ORDER_PRODUCT op" + update + ", dbo.PRODUCT_SKU currentSku" + hold
                + ", dbo.PRODUCT_VARIANT v" + update + ", dbo.PRODUCT p" + hold
                + "WHERE currentSku.sku_id=op.sku_id AND v.variant_id=currentSku.variant_id "
                + "AND p.product_id=v.product_id AND op.order_id=? "
                + "ORDER BY v.variant_id,op.order_product_id";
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
        String options = "SELECT s.sku_id,s.sku_code FROM dbo.PRODUCT_SKU s" + update
                + ", dbo.PRODUCT_VARIANT v" + hold + ", dbo.PRODUCT p" + hold
                + "WHERE v.variant_id=s.variant_id AND p.product_id=v.product_id "
                + "AND s.variant_id=? AND s.is_active=1 AND s.is_defective=0 AND v.is_active=1 "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.ORDER_PRODUCT otherLine" + hold
                + ", dbo.[ORDER] otherOrder" + hold
                + "WHERE otherOrder.order_id=otherLine.order_id "
                + "AND otherLine.sku_id=s.sku_id AND otherLine.order_id<>? "
                + "AND (otherOrder.order_status NOT IN ('CANCELLED','EXPIRED') OR (otherOrder.order_status='CANCELLED' AND otherOrder.stock_restored_at IS NULL AND otherLine.sku_code_snapshot IS NOT NULL)) "
                + "AND NOT (otherOrder.order_status IN ('PENDING_PAYMENT','PENDING_CONFIRMATION') "
                + "AND otherLine.sku_code_snapshot IS NULL) "
                + "AND NOT " + returnedToStock("otherLine", "otherOrder") + ") "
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
        Set<Integer> unused = new TreeSet<>(selected);
        unused.removeAll(g.lines.keySet());
        Iterator<Integer> extra = unused.iterator();
        String change = "UPDATE dbo.ORDER_PRODUCT SET sku_id=?,sku_code_snapshot=?,quantity=1,product_name_snapshot=COALESCE(product_name_snapshot,?) "
                + "WHERE order_id=? AND order_product_id=? AND sku_id=?";
        try (PreparedStatement ps = c.prepareStatement(change)) {
            for (Map.Entry<Integer,Integer> line : g.lines.entrySet()) {
                int id = selected.contains(line.getKey()) ? line.getKey() : extra.next();
                ps.setInt(1, id);
                ps.setString(2, g.choices.get(id));
                ps.setNString(3, g.name);
                ps.setInt(4, orderId);
                ps.setInt(5, line.getValue());
                ps.setInt(6, line.getKey());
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
