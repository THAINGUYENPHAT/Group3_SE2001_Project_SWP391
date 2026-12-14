package dao;

import db.DBContext;
import model.ProductSku;
import java.io.Serializable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

// UC-20.4: both operations affect one physical SKU, never its shared variant.
public class SkuHardDeleteDAO extends DBContext {

    public static final class Target implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int accountId, productId, variantId, skuId, stock, reserved;
        public final String code;
        public final boolean active, permanent;

        public Target(int accountId, ProductSku sku, boolean permanent) {
            this.accountId = accountId;
            this.productId = sku.getProductId();
            this.variantId = sku.getVariantId();
            this.skuId = sku.getSkuId();
            this.code = sku.getSkuCode();
            this.active = sku.isActive();
            this.stock = sku.getStockQuantity();
            this.reserved = sku.getReservedQuantity();
            this.permanent = permanent;
        }
    }

    public void executeConfirmed(Target target, int actorId, String ip) throws SQLException {
        if (target == null || actorId <= 0 || target.accountId != actorId
                || target.productId <= 0 || target.variantId <= 0 || target.skuId <= 0) {
            throw new IllegalArgumentException("Thông tin xác nhận SKU không hợp lệ.");
        }
        try (Connection conn = getConnection()) {
            if (conn == null) throw new SQLException("Không có kết nối Database.");
            conn.setAutoCommit(false);
            try {
                ProductSkuDAO.requireActiveAdmin(conn, actorId);
                lockAndVerify(conn, target);
                if (target.permanent) {
                    checkPermanent(conn, target);
                } else {
                    checkDeactivation(conn, target);
                }
                changeOne(conn, target);
                audit(conn, target, ip);
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException failure) {
                    ex.addSuppressed(failure);
                }
                if (ex instanceof SQLException && ((SQLException) ex).getErrorCode() == 547) {
                    throw new IllegalArgumentException("Dữ liệu khác đang tham chiếu SKU này.", ex);
                }
                throw ex;
            }
        }
    }

    private void lockAndVerify(Connection conn, Target t) throws SQLException {
        // Lock in the same order as savePhysicalSku.
        String variant = "SELECT stock_quantity,reserved_quantity FROM dbo.PRODUCT_VARIANT "
                + "WITH (UPDLOCK,HOLDLOCK) WHERE product_id=? AND variant_id=?";
        try (PreparedStatement ps = conn.prepareStatement(variant)) {
            ps.setInt(1, t.productId);
            ps.setInt(2, t.variantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != t.stock || rs.getInt(2) != t.reserved) {
                    throw new IllegalArgumentException("Biến thể hoặc tồn kho đã thay đổi. Hãy xác nhận lại.");
                }
            }
        }
        String sku = "SELECT sku_code,is_active FROM dbo.PRODUCT_SKU WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE variant_id=? AND sku_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sku)) {
            ps.setInt(1, t.variantId);
            ps.setInt(2, t.skuId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || !rs.getString(1).equals(t.code) || rs.getBoolean(2) != t.active) {
                    throw new IllegalArgumentException("SKU đã thay đổi hoặc bị xóa. Hãy kiểm tra lại.");
                }
            }
        }
    }

    private void checkPermanent(Connection conn, Target t) throws SQLException {
        // Even cancelled or expired orders retain their original SKU references.
        if (exists(conn, "SELECT 1 FROM dbo.ORDER_PRODUCT WITH (HOLDLOCK) WHERE sku_id=?", t.skuId)
                || exists(conn, "SELECT 1 FROM dbo.PRODUCT_REVIEW WITH (HOLDLOCK) WHERE sku_id=?", t.skuId)
                || exists(conn, "SELECT 1 FROM dbo.RETURN_REQUEST_PRODUCT WITH (HOLDLOCK) WHERE sku_id=?", t.skuId)) {
            throw new IllegalArgumentException("Không thể xóa SKU có lịch sử đơn hàng, đánh giá hoặc trả hàng.");
        }
        if (t.stock > 0 || t.reserved > 0) {
            throw new IllegalArgumentException("Biến thể còn tồn kho hoặc giữ chỗ. Không thể xóa vĩnh viễn.");
        }
        if (ProductSkuDAO.countSkus(conn, t.variantId) == 1
                && exists(conn, "SELECT 1 FROM dbo.CART_PRODUCT WITH (HOLDLOCK) WHERE variant_id=?", t.variantId)) {
            throw new IllegalArgumentException("Không thể xóa SKU cuối của biến thể còn trong giỏ hàng.");
        }
    }

    private void checkDeactivation(Connection conn, Target t) throws SQLException {
        if (!t.active) throw new IllegalArgumentException("SKU đã ngừng bán.");
        ProductSkuDAO.checkOrderProtection(conn, t.skuId);
        if (t.reserved > 0 && ProductSkuDAO.countOtherActiveSkus(conn, t.variantId, t.skuId) == 0) {
            throw new IllegalArgumentException("Không thể ngừng bán SKU cuối đang hoạt động khi có hàng giữ chỗ.");
        }
    }

    private boolean exists(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void changeOne(Connection conn, Target t) throws SQLException {
        String sql = t.permanent
                ? "DELETE FROM dbo.PRODUCT_SKU WHERE sku_id=? AND variant_id=?"
                : "UPDATE dbo.PRODUCT_SKU SET is_active=0 WHERE sku_id=? AND variant_id=? AND is_active=1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.skuId);
            ps.setInt(2, t.variantId);
            if (ps.executeUpdate() != 1) throw new SQLException("Không thể cập nhật đúng một SKU.");
        }
    }

    private void audit(Connection conn, Target t, String ip) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id,action,entity_type,entity_id,description,ip_address) "
                + "VALUES (?,?,'PRODUCT_SKU',?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.accountId);
            ps.setString(2, t.permanent ? "HARD_DELETE_SKU" : "DEACTIVATE_SKU");
            ps.setInt(3, t.skuId);
            ps.setNString(4, "Product #" + t.productId + ", variant #" + t.variantId + ", SKU " + t.code);
            ps.setString(5, ip);
            if (ps.executeUpdate() != 1) throw new SQLException("Không thể ghi audit SKU.");
        }
    }
}
