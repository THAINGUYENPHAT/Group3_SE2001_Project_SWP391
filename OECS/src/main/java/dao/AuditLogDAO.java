package dao;

import db.DBContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.AuditLog;

public class AuditLogDAO extends DBContext {

    private static final Logger LOGGER = Logger.getLogger(AuditLogDAO.class.getName());
    public static final int PAGE_SIZE = 20;

    // Use the business transaction so a rollback also removes the audit event.
    static void record(Connection conn, Integer accountId, String action, String type,
            long entityId, String description) throws SQLException {
        String sql = "INSERT INTO dbo.AUDIT_LOG (actor_account_id, actor_identifier, action, entity_type, entity_id, description) "
                + "SELECT account_id, COALESCE(NULLIF(email, ''), username), ?, ?, ?, ? "
                + "FROM dbo.EMPLOYEE WHERE account_id = ?";
        if (accountId == null) {
            if (!insert(conn, new AuditLog(null, "SYSTEM", action, type, entityId, description, null))) {
                throw new SQLException("Cannot record system event " + action);
            }
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, action);
            ps.setString(2, type);
            ps.setLong(3, entityId);
            ps.setNString(4, description);
            ps.setInt(5, accountId);
            if (ps.executeUpdate() != 1) throw new SQLException("Cannot record " + action);
        }
    }

    public boolean insert(AuditLog log) {
        try (Connection conn = getConnection()) {
            return insert(conn, log);
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Không thể ghi nhật ký hệ thống!", ex);
            return false;
        }
    }

    /**
     * UC-17.2, UC-17.3 and UC-17.4 use the caller's connection so a failed audit insert can roll
     * back the brand change.
     */
    public static boolean insert(Connection conn, AuditLog log) throws SQLException {
        if (conn == null) {
            throw new SQLException("Không thể kết nối Database!");
        }
        String sql = "INSERT INTO dbo.AUDIT_LOG "
                + "(actor_account_id, actor_identifier, action, entity_type, entity_id, description, ip_address) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (log.getActorUserId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setInt(1, log.getActorUserId());
            }

            ps.setString(2, log.getActorIdentifier());
            ps.setString(3, log.getAction());
            ps.setString(4, log.getEntityType());

            if (log.getEntityId() == null) {
                ps.setNull(5, Types.BIGINT);
            } else {
                ps.setLong(5, log.getEntityId());
            }

            ps.setNString(6, log.getDescription());
            ps.setString(7, log.getIpAddress());

            return ps.executeUpdate() == 1;
        }
    }

    public List<AuditLog> getAll() {
        return search(null, null, null);
    }

    public List<AuditLog> search(String keyword, String action, String entityType) {
        List<AuditLog> logs = new ArrayList<>();

        String search = Objects.toString(keyword, "").trim();
        String selectedAction = Objects.toString(action, "").trim();
        String selectedEntityType = Objects.toString(entityType, "").trim();

        String sql = "SELECT log_id, actor_account_id, actor_identifier, action, "
                + "entity_type, entity_id, description, ip_address, created_at "
                + "FROM dbo.AUDIT_LOG "
                + "WHERE (? = '' OR actor_identifier LIKE ? OR description LIKE ?) "
                + "AND (? = '' OR action = ?) "
                + "AND (? = '' OR entity_type = ?) "
                + "ORDER BY created_at DESC, log_id DESC";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setNString(1, search);
                ps.setNString(2, "%" + search + "%");
                ps.setNString(3, "%" + search + "%");
                ps.setString(4, selectedAction);
                ps.setString(5, selectedAction);
                ps.setString(6, selectedEntityType);
                ps.setString(7, selectedEntityType);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        logs.add(mapAuditLog(rs));
                    }
                }
            }
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Không thể truy vấn nhật ký hệ thống!", ex);
        }

        return logs;
    }

    public Map<String, Object> searchPage(String keyword, String action, String entityType, int requestedPage) {
        String search = Objects.toString(keyword, "").trim();
        String selectedAction = Objects.toString(action, "").trim();
        String selectedEntityType = Objects.toString(entityType, "").trim();
        String pattern = "%" + search + "%";

        String actor = "COALESCE(NULLIF(l.actor_identifier, ''), NULLIF(a.email, ''), a.username)";

        StringBuilder base = new StringBuilder(" FROM dbo.AUDIT_LOG l "
                + "LEFT JOIN dbo.IDENTITY_DIRECTORY a ON a.account_id = l.actor_account_id "
                + "WHERE 1 = 1 ");
        List<String> params = new ArrayList<>();

        if (!search.isEmpty()) {
            base.append("AND (").append(actor).append(" LIKE ? ")
                    .append("OR l.description LIKE ? OR l.action LIKE ? OR l.entity_type LIKE ? ")
                    .append("OR l.ip_address LIKE ? OR CONVERT(NVARCHAR(20), l.log_id) LIKE ? ")
                    .append("OR CONVERT(NVARCHAR(20), l.actor_account_id) LIKE ? ")
                    .append("OR CONVERT(NVARCHAR(20), l.entity_id) LIKE ?) ");

            for (int i = 0; i < 8; i++) {
                params.add(pattern);
            }
        }

        if (!selectedAction.isEmpty()) {
            base.append("AND l.action = ? ");
            params.add(selectedAction);
        }

        if (!selectedEntityType.isEmpty()) {
            base.append("AND l.entity_type = ? ");
            params.add(selectedEntityType);
        }

        String summarySql = "SELECT COUNT_BIG(*) AS total_logs, "
                + "COUNT_BIG(CASE WHEN created_at >= CONVERT(DATE, SYSDATETIME()) "
                + "AND created_at < DATEADD(DAY, 1, CONVERT(DATE, SYSDATETIME())) THEN 1 END) AS today_logs "
                + "FROM dbo.AUDIT_LOG";

        String filterSql = "SELECT DISTINCT action, entity_type FROM dbo.AUDIT_LOG";

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            long totalLogs;
            long todayLogs;

            try (PreparedStatement ps = conn.prepareStatement(summarySql); ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Không đọc được thống kê nhật ký.");
                }
                totalLogs = rs.getLong("total_logs");
                todayLogs = rs.getLong("today_logs");
            }

            Set<String> actions = new TreeSet<>();
            Set<String> entityTypes = new TreeSet<>();

            try (PreparedStatement ps = conn.prepareStatement(filterSql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    actions.add(rs.getString("action"));
                    entityTypes.add(rs.getString("entity_type"));
                }
            }

            if (!selectedAction.isEmpty()) {
                actions.add(selectedAction);
            }
            if (!selectedEntityType.isEmpty()) {
                entityTypes.add(selectedEntityType);
            }

            String countSql = "SELECT COUNT_BIG(*) " + base;
            long filteredLogs;

            try (PreparedStatement ps = conn.prepareStatement(countSql)) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setNString(i + 1, params.get(i));
                }

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Không đếm được nhật ký phù hợp bộ lọc.");
                    }
                    filteredLogs = rs.getLong(1);
                }
            }

            long totalPages = Math.max(1L, Math.min(Integer.MAX_VALUE,
                    filteredLogs / PAGE_SIZE + (filteredLogs % PAGE_SIZE == 0 ? 0 : 1)));
            int page = (int) Math.min(totalPages, Math.max(1, requestedPage));
            long offset = (long) (page - 1) * PAGE_SIZE;

            String sql = "SELECT l.log_id, l.actor_account_id, " + actor + " AS actor_identifier, "
                    + "l.action, l.entity_type, l.entity_id, l.description, l.ip_address, l.created_at "
                    + base + "ORDER BY l.created_at DESC, l.log_id DESC "
                    + "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

            List<AuditLog> logs = new ArrayList<>();

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setNString(i + 1, params.get(i));
                }
                ps.setLong(params.size() + 1, offset);
                ps.setInt(params.size() + 2, PAGE_SIZE);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        logs.add(mapAuditLog(rs));
                    }
                }
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("auditLogs", logs);
            result.put("totalLogs", totalLogs);
            result.put("todayLogs", todayLogs);
            result.put("filteredLogs", filteredLogs);
            result.put("availableActions", new ArrayList<>(actions));
            result.put("availableEntityTypes", new ArrayList<>(entityTypes));
            result.put("currentPage", page);
            result.put("totalPages", totalPages);
            result.put("pageSize", PAGE_SIZE);

            return result;
        } catch (SQLException ex) {
            throw new IllegalStateException("Không thể tải nhật ký hệ thống!", ex);
        }
    }

    private AuditLog mapAuditLog(ResultSet rs) throws SQLException {
        AuditLog log = new AuditLog();

        log.setLogId(rs.getLong("log_id"));
        log.setActorUserId(rs.getObject("actor_account_id", Integer.class));
        log.setActorIdentifier(rs.getString("actor_identifier"));
        log.setAction(rs.getString("action"));
        log.setEntityType(rs.getString("entity_type"));
        log.setEntityId(rs.getObject("entity_id", Long.class));
        log.setDescription(rs.getString("description"));
        log.setIpAddress(rs.getString("ip_address"));
        log.setCreatedAt(rs.getTimestamp("created_at"));

        return log;
    }
}
