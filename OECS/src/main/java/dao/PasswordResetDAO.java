package dao;

import db.DBContext;
import model.PasswordResetToken;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class PasswordResetDAO {

    public boolean createToken(PasswordResetToken token) throws SQLException {

        String sql = "INSERT INTO dbo.PASSWORD_RESET_TOKEN "
                + "(account_id, token_hash, expires_at) "
                + "VALUES (?, ?, ?)";

        boolean success = false;

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                int accountId = token.getAccountId();

                if (lockActiveAccount(conn, accountId)) {

                    invalidateTokens(conn, accountId);

                    try (PreparedStatement ps = conn.prepareStatement(sql)) {
                        ps.setInt(1, accountId);
                        ps.setString(2, token.getTokenHash());
                        ps.setTimestamp(3, token.getExpiresAt());

                        success = ps.executeUpdate() == 1;
                    }
                }

                if (success) {
                    conn.commit();
                } else {
                    conn.rollback();
                }

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }

        return success;
    }

    public PasswordResetToken findValidToken(String tokenHash) throws SQLException {

        String sql = "SELECT t.reset_id, t.account_id, "
                + "t.token_hash, t.expires_at, t.used_at, t.created_at "
                + "FROM dbo.PASSWORD_RESET_TOKEN t, dbo.ACCOUNT a "
                + "WHERE t.account_id = a.account_id "
                + "AND t.token_hash = ? "
                + "AND t.used_at IS NULL "
                + "AND t.expires_at > SYSDATETIME() "
                + "AND a.is_active = 1 "
                + "AND a.deleted_at IS NULL";

        PasswordResetToken token = null;

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, tokenHash);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {
                        token = new PasswordResetToken(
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
        }

        return token;
    }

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

        boolean success = false;

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            conn.setAutoCommit(false);

            try {
                Integer accountId = null;

                try (PreparedStatement ps = conn.prepareStatement(selectSql)) {
                    ps.setString(1, tokenHash);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            accountId = rs.getInt("account_id");
                        }
                    }
                }

                if (accountId != null && lockActiveAccount(conn, accountId)) {

                    boolean tokenConsumed;

                    try (PreparedStatement ps = conn.prepareStatement(consumeSql)) {
                        ps.setInt(1, accountId);
                        ps.setString(2, tokenHash);

                        tokenConsumed = ps.executeUpdate() == 1;
                    }

                    if (tokenConsumed) {

                        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                            ps.setString(1, passwordHash);
                            ps.setInt(2, accountId);

                            success = ps.executeUpdate() == 1;
                        }

                        if (success) {
                            invalidateTokens(conn, accountId);
                        }
                    }
                }

                if (success) {
                    conn.commit();
                } else {
                    conn.rollback();
                }

            } catch (SQLException | RuntimeException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            }
        }

        return success;
    }

    public boolean markAsUsed(int resetId) throws SQLException {

        String sql = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                + "SET used_at = SYSDATETIME() "
                + "WHERE reset_id = ? "
                + "AND used_at IS NULL "
                + "AND expires_at > SYSDATETIME()";

        boolean success;

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, resetId);
                success = ps.executeUpdate() == 1;
            }
        }

        return success;
    }

    public void invalidateOldTokens(int accountId) throws SQLException {

        try (Connection conn = new DBContext().getConnection()) {

            if (conn == null) {
                throw new SQLException("Không thể kết nối Database!");
            }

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

    private void invalidateTokens(Connection conn, int accountId) throws SQLException {

        String sql = "UPDATE dbo.PASSWORD_RESET_TOKEN "
                + "SET used_at = SYSDATETIME() "
                + "WHERE account_id = ? "
                + "AND used_at IS NULL";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, accountId);
            ps.executeUpdate();
        }
    }

    private boolean lockActiveAccount(Connection conn, int accountId) throws SQLException {

        String sql = "SELECT account_id "
                + "FROM dbo.ACCOUNT "
                + "WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE account_id = ? "
                + "AND is_active = 1 "
                + "AND deleted_at IS NULL";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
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