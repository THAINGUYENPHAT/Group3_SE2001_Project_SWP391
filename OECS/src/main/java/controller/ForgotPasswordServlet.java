package controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.EmailService;
import service.PasswordResetService;

@WebServlet(name = "ForgotPasswordServlet", urlPatterns = {"/forgot-password"})
public class ForgotPasswordServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(ForgotPasswordServlet.class.getName());

    private final PasswordResetService passwordResetService = new PasswordResetService();

    private final EmailService emailService = new EmailService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.getRequestDispatcher("/WEB-INF/forgot-password.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String email = request.getParameter("email");

        String errorMessage = null;

        try {

            if (email == null || email.trim().isEmpty()) {

                errorMessage = "Vui lòng nhập email!";

            } else {

                email = email.trim();

                if (!emailService.emailExists(email)) {

                    errorMessage = "Email chưa được đăng ký trong hệ thống";

                } else {

                    String token = passwordResetService.createResetToken(email, 15);

                    if (token == null) {

                        errorMessage = "Không thể tạo liên kết đặt lại mật khẩu. Vui lòng thử lại sau!";

                    } else {

                        String resetLink = buildResetLink(request, token);

                        boolean sent = emailService
                                .sendResetPasswordEmail(email, resetLink);

                        if (!sent) {

                            LOGGER.log(Level.WARNING, "Không thể gửi email reset password tới: {0}", email);

                            errorMessage = "Không thể gửi email đặt lại mật khẩu. Vui lòng thử lại sau!";
                        }
                    }
                }
            }

        } catch (Exception ex) {

            LOGGER.log(Level.SEVERE, "Lỗi xử lý quên mật khẩu!", ex);

            errorMessage = "Đã xảy ra lỗi. Vui lòng thử lại sau!";
        }

        if (errorMessage != null) {

            request.setAttribute("errorMessage", errorMessage);

        } else {

            request.setAttribute("successMessage", "Liên kết đặt lại mật khẩu đã được gửi đến email của bạn.");
        }

        request.getRequestDispatcher("/WEB-INF/forgot-password.jsp").forward(request, response);
    }

    private String buildResetLink(HttpServletRequest request, String token) {

        StringBuilder url = new StringBuilder();

        url.append(request.getScheme()).append("://").append(request.getServerName());

        int port = request.getServerPort();

        boolean defaultHttpPort = request.getScheme().equals("http") && port == 80;

        boolean defaultHttpsPort = request.getScheme().equals("https") && port == 443;

        if (!defaultHttpPort && !defaultHttpsPort) {
            url.append(":").append(port);
        }

        url.append(request.getContextPath()).append("/reset-password?token=")
                .append(URLEncoder.encode(token, StandardCharsets.UTF_8));

        return url.toString();
    }
}
