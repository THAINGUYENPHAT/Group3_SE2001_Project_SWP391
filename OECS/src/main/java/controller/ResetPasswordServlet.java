package controller;

import dao.AccountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.PasswordResetToken;
import model.Account;
import service.AuditLogService;
import service.PasswordResetService;

@WebServlet(name = "ResetPasswordServlet", urlPatterns = {"/reset-password"})
public class ResetPasswordServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(ResetPasswordServlet.class.getName());
    private final PasswordResetService passwordResetService = new PasswordResetService();
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String token = request.getParameter("token");
        String errorMessage = null;

        try {

            if (token == null || token.trim().isEmpty()) {

                errorMessage = "Liên kết đặt lại mật khẩu không hợp lệ!";

            } else {

                PasswordResetToken resetToken = passwordResetService.validateToken(token);

                if (resetToken == null) {

                    errorMessage = "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn!";

                } else {

                    request.setAttribute("token", token);
                }
            }

        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Lỗi kiểm tra reset token!", ex);
            errorMessage = "Đã xảy ra lỗi. Vui lòng thử lại sau!";
        }

        if (errorMessage != null) {
            request.setAttribute("errorMessage", errorMessage);
        }

        request.getRequestDispatcher("/WEB-INF/reset-password.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String token = request.getParameter("token");
        String newPassword = request.getParameter("newPassword");
        String confirmPassword = request.getParameter("confirmPassword");

        String errorMessage = null;

        try {

            if (token == null || token.trim().isEmpty()) {

                errorMessage = "Liên kết đặt lại mật khẩu không hợp lệ!";

            } else if (newPassword == null
                    || newPassword.trim().isEmpty()
                    || confirmPassword == null
                    || confirmPassword.trim().isEmpty()) {

                errorMessage = "Vui lòng nhập đầy đủ mật khẩu mới!";
                request.setAttribute("token", token);

            } else if (newPassword.length() < 6 || newPassword.length() > 128) {

                errorMessage = "Mật khẩu phải có từ 6 đến 128 ký tự!";
                request.setAttribute("token", token);

            } else if (!newPassword.equals(confirmPassword)) {

                errorMessage = "Mật khẩu xác nhận không khớp!";
                request.setAttribute("token", token);

            } else {

                PasswordResetToken resetToken = passwordResetService.validateToken(token);

                if (resetToken == null) {

                    errorMessage = "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn!";

                } else {

                    boolean success = passwordResetService.resetPassword(token, newPassword);

                    if (!success) {

                        errorMessage = "Liên kết đặt lại mật khẩu không hợp lệ hoặc đã hết hạn!";

                    } else {

                        try {
                            AccountDAO userDAO = new AccountDAO();
                            Account user = userDAO.getAccountById(resetToken.getAccountId());

                            if (user != null) {

                                if (!auditLogService.log(
                                        user,
                                        "RESET_PASSWORD",
                                        "ACCOUNT",
                                        (long) user.getAccountId(),
                                        "Reset account password successfully",
                                        request)) {

                                    LOGGER.warning("Không ghi được Audit Log đặt lại mật khẩu.");
                                }
                            }

                        } catch (RuntimeException auditEx) {
                            LOGGER.log(Level.WARNING, "Lỗi ghi Audit Log đặt lại mật khẩu!", auditEx);
                        }
                    }
                }
            }

        } catch (Exception ex) {

            LOGGER.log(Level.SEVERE, "Lỗi đặt lại mật khẩu!", ex);
            errorMessage = "Đã xảy ra lỗi. Vui lòng thử lại sau!";
            request.setAttribute("token", token);
        }

        if (errorMessage != null) {

            request.setAttribute("errorMessage", errorMessage);

            request.getRequestDispatcher("/WEB-INF/reset-password.jsp").forward(request, response);

        } else {

            HttpSession session = request.getSession();

            session.setAttribute("resetPasswordMessage",
                    "Đặt lại mật khẩu thành công. Bạn có thể đăng nhập bằng mật khẩu mới.");

            response.sendRedirect(request.getContextPath() + "/login");
        }
    }
}