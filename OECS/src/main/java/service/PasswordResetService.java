package service;

import dao.PasswordResetDAO;
import dao.AccountDAO;
import model.PasswordResetToken;
import model.Account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.util.Base64;

public class PasswordResetService {

    private final AccountDAO userDAO = new AccountDAO();
    private final PasswordResetDAO passwordResetDAO = new PasswordResetDAO();
    private static final SecureRandom RANDOM = new SecureRandom();

    public String createResetToken(String email, int expiryMinutes) throws Exception {

        String result = null;

        if (email != null
                && !email.trim().isEmpty()
                && email.trim().length() <= 100
                && expiryMinutes > 0
                && expiryMinutes <= 1440) {

            Account user = userDAO.findByEmail(email.trim());

            if (user != null) {
                String rawToken = generateToken();
                String tokenHash = hashToken(rawToken);
                long expireTime = System.currentTimeMillis() + expiryMinutes * 60_000L;

                PasswordResetToken token = new PasswordResetToken(
                        user.getAccountId(),
                        tokenHash,
                        new Timestamp(expireTime));

                if (passwordResetDAO.createToken(token)) {
                    result = rawToken;
                }
            }
        }

        return result;
    }

    public PasswordResetToken validateToken(String rawToken) throws Exception {

        PasswordResetToken token = null;

        if (isTokenFormatValid(rawToken)) {
            token = passwordResetDAO.findValidToken(hashToken(rawToken));
        }

        return token;
    }

    public boolean resetPassword(String rawToken, String newPassword) throws Exception {

        boolean success = false;

        if (isTokenFormatValid(rawToken)
                && newPassword != null
                && newPassword.length() >= 6
                && newPassword.length() <= 128) {

            success = passwordResetDAO.resetPasswordAtomically(
                    hashToken(rawToken), newPassword);
        }

        return success;
    }

    private boolean isTokenFormatValid(String rawToken) {
        return rawToken != null && rawToken.matches("[A-Za-z0-9_-]{43}");
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String rawToken) throws Exception {

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();

        for (byte b : hash) {
            result.append(String.format("%02x", b & 0xff));
        }

        return result.toString();
    }
}