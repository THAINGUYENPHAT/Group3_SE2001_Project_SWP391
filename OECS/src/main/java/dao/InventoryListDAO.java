package dao;

import db.DBContext;
import model.InventoryItem;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class InventoryListDAO extends DBContext {

    // =====================================================
    // INVENTORY PAGE DATA
    // =====================================================
    public static class Page {

        public int total;
        public boolean exact;

        public final Map<Integer, List<InventoryItem>> groups
                = new LinkedHashMap<>();

        public final Map<Integer, String> images
                = new HashMap<>();

        public final Map<Integer, Map<String, String>> attrs
                = new HashMap<>();
    }

    // =====================================================
    // UC-22.1: VIEW STOCK BY PRODUCT
    // =====================================================
    public Page load(
            String key,
            String status,
            int page,
            int size,
            int id)
            throws SQLException {

        String like = "%"
                + key.replace("~", "~~")
                        .replace("%", "~%")
                        .replace("_", "~_")
                        .replace("[", "~[")
                + "%";

        String sql = "WITH hit AS (\n" + "    SELECT TOP 1 variant_id\n" + "    FROM dbo.PRODUCT_SKU\n" + "    WHERE sku_code = ?\n" + "    AND sku_code <> ''\n" + "    ORDER BY variant_id\n" + "),\n" + "\n" + "candidates AS (\n" + "    SELECT\n" + "        v.variant_id,\n" + "        v.product_id,\n" + "        p.product_name,\n" + "        p.image_url,\n" + "        v.stock_quantity,\n" + "        v.defective_quantity,\n" + "        v.is_active AS va,\n" + "\n" + "        CASE\n" + "            WHEN p.is_active = 1\n" + "            AND p.is_archived = 0\n" + "            THEN 1\n" + "            ELSE 0\n" + "        END AS pa,\n" + "\n" + "        v.stock_quantity\n" + "        - v.defective_quantity AS avail,\n" + "\n" + "        CASE\n" + "            WHEN v.is_active = 1\n" + "            AND p.is_active = 1\n" + "            AND p.is_archived = 0\n" + "            THEN 1\n" + "            ELSE 0\n" + "        END AS enabled,\n" + "\n" + "        h.variant_id AS exact_id\n" + "\n" + "    FROM dbo.PRODUCT_VARIANT v\n" + "\n" + "    JOIN dbo.PRODUCT p\n" + "        ON p.product_id = v.product_id\n" + "\n" + "    LEFT JOIN hit h\n" + "        ON 1 = 1\n" + "\n" + "    WHERE (? = 0 OR v.variant_id = ?)\n" + "\n" + "    AND (\n" + "        v.variant_id = h.variant_id\n" + "\n" + "        OR (\n" + "            h.variant_id IS NULL\n" + "\n" + "            AND (\n" + "                ? = N''\n" + "\n" + "                OR p.product_name\n" + "                    LIKE ? ESCAPE '~'\n" + "\n" + "                OR EXISTS (\n" + "                    SELECT 1\n" + "                    FROM dbo.PRODUCT_SKU s\n" + "                    WHERE s.variant_id = v.variant_id\n" + "                    AND s.sku_code LIKE ? ESCAPE '~'\n" + "                )\n" + "            )\n" + "        )\n" + "    )\n" + "),\n" + "\n" + "matched AS (\n" + "    SELECT *\n" + "    FROM candidates\n" + "\n" + "    WHERE ? = 'ALL'\n" + "\n" + "    OR (\n" + "        ? = 'LOW'\n" + "        AND enabled = 1\n" + "        AND avail BETWEEN 1 AND 5\n" + "    )\n" + "\n" + "    OR (\n" + "        ? = 'OUT'\n" + "        AND enabled = 1\n" + "        AND avail = 0\n" + "    )\n" + "\n" + "    OR (\n" + "        ? = 'DEFECTIVE'\n" + "        AND defective_quantity > 0\n" + "    )\n" + "),\n" + "\n" + "ranked AS (\n" + "    SELECT\n" + "        product_id,\n" + "\n" + "        COUNT(*) OVER() AS total,\n" + "\n" + "        ROW_NUMBER() OVER(\n" + "            ORDER BY\n" + "                MAX(enabled) DESC,\n" + "                MIN(avail),\n" + "                product_id DESC\n" + "        ) AS rn\n" + "\n" + "    FROM matched\n" + "    GROUP BY product_id\n" + ")\n" + "\n" + "SELECT\n" + "    m.*,\n" + "    r.total,\n" + "\n" + "    (\n" + "        SELECT MAX(movement_id)\n" + "        FROM dbo.INVENTORY_MOVEMENT\n" + "        WHERE variant_id = m.variant_id\n" + "    ) AS last_id,\n" + "\n" + "    a.attribute_name,\n" + "    av.text_value,\n" + "    av.numeric_value,\n" + "    av.boolean_value,\n" + "    a.unit\n" + "\n" + "FROM ranked r\n" + "\n" + "JOIN matched m\n" + "    ON m.product_id = r.product_id\n" + "\n" + "LEFT JOIN dbo.VARIANT_ATTRIBUTE_VALUE av\n" + "    ON av.variant_id = m.variant_id\n" + "\n" + "LEFT JOIN dbo.ATTRIBUTE a\n" + "    ON a.attribute_id = av.attribute_id\n" + "\n" + "WHERE r.rn BETWEEN ? AND ?\n" + "\n" + "ORDER BY\n" + "    r.rn,\n" + "    m.enabled DESC,\n" + "    m.avail,\n" + "    m.variant_id,\n" + "    av.attribute_id\n";

        Page result = new Page();

        try (Connection conn = getConnection()) {

            if (conn == null) {

                throw new SQLException(
                        "Không thể kết nối cơ sở dữ liệu."
                );
            }

            try (PreparedStatement ps
                    = conn.prepareStatement(sql)) {

                ps.setString(1, key);

                ps.setInt(2, id);
                ps.setInt(3, id);

                ps.setNString(4, key);
                ps.setNString(5, like);
                ps.setString(6, like);

                for (int i = 7; i <= 10; i++) {

                    ps.setString(i, status);
                }

                ps.setLong(
                        11,
                        (page - 1L) * size + 1
                );

                ps.setLong(
                        12,
                        (long) page * size
                );

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        int productId
                                = rs.getInt("product_id");

                        int variantId
                                = rs.getInt("variant_id");

                        // =====================================
                        // CREATE INVENTORY ITEM ONCE
                        // =====================================
                        if (!result.attrs.containsKey(variantId)) {

                            result.total = rs.getInt("total");

                            result.exact
                                    = rs.getObject("exact_id") != null;

                            result.images.put(
                                    productId,
                                    rs.getString("image_url")
                            );

                            result.attrs.put(
                                    variantId,
                                    new LinkedHashMap<>()
                            );

                            InventoryItem item = new InventoryItem(
                                    variantId,
                                    productId,
                                    rs.getString("product_name"),
                                    "",
                                    rs.getInt("stock_quantity"),
                                    0,
                                    rs.getInt("defective_quantity"),
                                    rs.getBoolean("va"),
                                    rs.getBoolean("pa"),
                                    rs.getLong("last_id")
                            );

                            result.groups.computeIfAbsent(
                                    productId,
                                    k -> new ArrayList<>()
                            ).add(item);
                        }

                        // =====================================
                        // LOAD DYNAMIC VARIANT ATTRIBUTES
                        // =====================================
                        String attributeName
                                = rs.getString("attribute_name");

                        if (attributeName != null) {

                            String value
                                    = rs.getString("text_value");

                            java.math.BigDecimal number
                                    = rs.getBigDecimal("numeric_value");

                            if (number != null) {

                                value = number.stripTrailingZeros()
                                        .toPlainString()
                                        + " "
                                        + Objects.toString(
                                                rs.getString("unit"),
                                                ""
                                        );
                            }

                            if (value == null) {

                                value = rs.getBoolean("boolean_value")
                                        ? "Có"
                                        : "Không";
                            }

                            result.attrs.get(variantId)
                                    .put(attributeName, value.trim());
                        }
                    }
                }
            }
        }

        return result;
    }

    public Map<String, Long> getWarehouseSummary()
            throws SQLException {

        String sql = "SELECT\n" + "    COALESCE(\n" + "        SUM(CAST(stock_quantity AS BIGINT)),\n" + "        0\n" + "    ) AS total_stock,\n" + "\n" + "    COALESCE(\n" + "        SUM(CAST(defective_quantity AS BIGINT)),\n" + "        0\n" + "    ) AS total_defective\n" + "\n" + "FROM dbo.PRODUCT_VARIANT\n";

        try (Connection conn = getConnection()) {

            if (conn == null) {

                throw new SQLException(
                        "Không thể kết nối cơ sở dữ liệu."
                );
            }

            try (PreparedStatement ps
                    = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {

                    throw new SQLException(
                            "Không thể tải tổng tồn kho."
                    );
                }

                long stock = rs.getLong("total_stock");

                long defective = rs.getLong("total_defective");

                return Map.of(
                        "stock", stock,
                        "defective", defective,
                        "available", stock - defective
                );
            }
        }
    }
}
