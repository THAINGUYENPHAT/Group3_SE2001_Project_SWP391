package dao;

import db.DBContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import model.PasswordResetToken;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class PasswordResetDAO {

    private Connection getConnection()
            throws SQLException {

        Connection conn = new DBContext().getConnection();

        if (conn == null) {

            throw new SQLException(
                    "Không thể kết nối database."
            );
        }

        return conn;
    }

    // 1. Tạo token mới
    public boolean createToken(PasswordResetToken token)
            throws SQLException {

        String sql
                = "INSERT INTO dbo.PASSWORD_RESET_TOKEN "
                + "(account_id, token_hash, expires_at) "
                + "VALUES (?, ?, ?)";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                int accountId = token.getAccountId();

                if (!lockActiveAccount(conn, accountId)) {

                    conn.rollback();
                    return false;
                }

                invalidateTokens(conn, accountId);

                try (PreparedStatement ps
                        = conn.prepareStatement(sql)) {

                    ps.setInt(1, accountId);

                    ps.setString(
                            2,
                            token.getTokenHash()
                    );

                    ps.setTimestamp(
                            3,
                            token.getExpiresAt()
                    );

                    if (ps.executeUpdate() != 1) {

                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }
    }

    // 2. Tìm token còn hiệu lực
    public PasswordResetToken findValidToken(
            String tokenHash)
            throws SQLException {

        String sql
                = "SELECT t.reset_id, t.account_id, "
                + "t.token_hash, t.expires_at, "
                + "t.used_at, t.created_at "
                + "FROM dbo.PASSWORD_RESET_TOKEN t "
                + "INNER JOIN dbo.ACCOUNT a "
                + "ON t.account_id = a.account_id "
                + "WHERE t.token_hash = ? "
                + "AND t.used_at IS NULL "
                + "AND t.expires_at > SYSDATETIME() "
                + "AND a.is_active = 1 "
                + "AND a.deleted_at IS NULL";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setString(1, tokenHash);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    return new PasswordResetToken(
                            rs.getInt("reset_id"),
                            rs.getInt("account_id"),
                            rs.getString("token_hash"),
                            rs.getTimestamp("expires_at"),
                            rs.getTimestamp("used_at"),
                            rs.getTimestamp("created_at")
                    );
                }
            }
        }

        return null;
    }

    // 3. Đặt lại mật khẩu trong Transaction
    public boolean resetPasswordAtomically(String tokenHash, String newPassword)
            throws SQLException {

        String selectSql = "SELECT account_id "
                + "FROM dbo.PASSWORD_RESET_TOKEN "
                + "WHERE token_hash = ?";

        String consumeSql = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                + "SET used_at = SYSDATETIME() "
                + "WHERE account_id = ? "
                + "AND token_hash = ? "
                + "AND used_at IS NULL "
                + "AND expires_at > SYSDATETIME()";

        String updateSql = "UPDATE dbo.ACCOUNT "
                + "SET password_hash = ? "
                + "WHERE account_id = ? "
                + "AND is_active = 1";

        String passwordHash = hashMd5(newPassword);

        try (Connection conn = getConnection()) {
            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                int accountId;

                // Lấy accountId từ token
                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setString(1, tokenHash);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }

                        accountId = rs.getInt("account_id");
                    }
                }

                // Kiểm tra và khóa bản ghi tài khoản
                if (!lockActiveAccount(conn, accountId)) {
                    conn.rollback();
                    return false;
                }

                // Kiểm tra và sử dụng token đúng một lần
                try (PreparedStatement ps = conn.prepareStatement(consumeSql)) {
                    ps.setInt(1, accountId);
                    ps.setString(2, tokenHash);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                // Cập nhật mật khẩu
                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    ps.setString(1, passwordHash);
                    ps.setInt(2, accountId);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                // Hủy tất cả token chưa sử dụng
                invalidateTokens(conn, accountId);

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }
    }

    // 4. Đánh dấu token đã sử dụng
    public boolean markAsUsed(int resetId)
            throws SQLException {

        String sql
                = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                + "SET used_at = SYSDATETIME() "
                + "WHERE reset_id = ? "
                + "AND used_at IS NULL "
                + "AND expires_at > SYSDATETIME()";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, resetId);

            return ps.executeUpdate() == 1;
        }
    }

    // 5. Vô hiệu hóa token cũ
    public void invalidateOldTokens(int accountId)
            throws SQLException {

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {

                if (lockActiveAccount(conn, accountId)) {

                    invalidateTokens(conn, accountId);
                }

                conn.commit();

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }
    }

    private void invalidateTokens(
            Connection conn,
            int accountId)
            throws SQLException {

        String sql
                = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                + "SET used_at = SYSDATETIME() "
                + "WHERE account_id = ? "
                + "AND used_at IS NULL";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);
            ps.executeUpdate();
        }
    }

    // 6. Khóa tài khoản trước khi xử lý token
    private boolean lockActiveAccount(
            Connection conn,
            int accountId)
            throws SQLException {

        String sql
                = "SELECT account_id "
                + "FROM dbo.ACCOUNT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE account_id = ? "
                + "AND is_active = 1 "
                + "AND deleted_at IS NULL";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(1, accountId);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next();
            }
        }
    }

    private String hashMd5(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));

            StringBuilder result = new StringBuilder();

            for (byte b : digest) {
                result.append(String.format("%02x", b));
            }

            return result.toString();

        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
