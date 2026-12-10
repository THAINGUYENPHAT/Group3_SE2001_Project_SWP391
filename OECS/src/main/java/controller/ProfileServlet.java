package controller;

import dao.UserDAO;
import model.User;
import service.AuditLogService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(name = "ProfileServlet", urlPatterns = {"/profile"})
public class ProfileServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(ProfileServlet.class.getName());

    private static final String EMAIL_REGEX
            = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private static final String PHONE_REGEX
            = "^0[35789]\\d{8}$";

    private final UserDAO dao = new UserDAO();

    private final AuditLogService auditLogService
            = new AuditLogService();

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        User user = getLoggedInUser(request);

        if (user == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return;
        }

        forwardWithProfile(request, response, user);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        User user = getLoggedInUser(request);

        if (user == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return;
        }

        String action = request.getParameter("action");

        try {

            if ("updateProfile".equals(action)) {

                updateProfile(request, user);

            } else if ("changePassword".equals(action)) {

                changePassword(request, user);

            } else {

                request.setAttribute(
                        "profileError",
                        "Thao tác không hợp lệ."
                );
            }

        } catch (Exception ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi xử lý Profile",
                    ex
            );

            request.setAttribute(
                    "profileError",
                    "Có lỗi hệ thống. Vui lòng thử lại."
            );
        }

        forwardWithProfile(request, response, user);
    }

    private void updateProfile(
            HttpServletRequest request,
            User user) {

        String email = trim(request.getParameter("email"));
        String phone = trim(request.getParameter("phone"));

        String address = user.isCustomer()
                ? trim(request.getParameter("address"))
                : null;

        if (email.length() > 100
                || !email.matches(EMAIL_REGEX)) {

            request.setAttribute(
                    "profileError",
                    "Email không hợp lệ."
            );

            return;
        }

        if (!phone.matches(PHONE_REGEX)) {

            request.setAttribute(
                    "profileError",
                    "Số điện thoại phải gồm 10 chữ số "
                    + "và bắt đầu bằng 03, 05, 07, 08 hoặc 09."
            );

            return;
        }

        int accountId = user.getAccountId();

        User current = dao.getProfileById(accountId);

        if (current == null || !current.isActive()) {

            request.setAttribute(
                    "profileError",
                    "Tài khoản không còn hợp lệ."
            );

            return;
        }

        if (!email.equalsIgnoreCase(current.getEmail())
                && dao.checkUserExist("", email)) {

            request.setAttribute(
                    "profileError",
                    "Email này đã được sử dụng."
            );

            return;
        }

        boolean updated = dao.updateProfile(
                accountId,
                email,
                phone,
                address,
                current.getFullName()
        );

        if (updated) {

            request.setAttribute(
                    "profileSuccess",
                    "Cập nhật thông tin cá nhân thành công."
            );

        } else {

            request.setAttribute(
                    "profileError",
                    "Cập nhật thông tin thất bại."
            );
        }
    }

    private void changePassword(
            HttpServletRequest request,
            User user) {

        String oldPassword
                = request.getParameter("oldPassword");

        String newPassword
                = request.getParameter("newPassword");

        String confirmPassword
                = request.getParameter("confirmPassword");

        if (oldPassword == null || oldPassword.isEmpty()) {

            request.setAttribute(
                    "pwdError",
                    "Vui lòng nhập mật khẩu hiện tại."
            );

            return;
        }

        if (newPassword == null
                || !newPassword.equals(confirmPassword)) {

            request.setAttribute(
                    "pwdError",
                    "Mật khẩu xác nhận không trùng khớp."
            );

            return;
        }

        if (newPassword.length() < 6
                || newPassword.length() > 128) {

            request.setAttribute(
                    "pwdError",
                    "Mật khẩu mới phải có từ 6 đến 128 ký tự."
            );

            return;
        }

        if (oldPassword.equals(newPassword)) {

            request.setAttribute(
                    "pwdError",
                    "Mật khẩu mới phải khác mật khẩu hiện tại."
            );

            return;
        }

        boolean changed = dao.changePassword(
                user.getAccountId(),
                oldPassword,
                newPassword
        );

        if (changed) {

            request.setAttribute(
                    "pwdSuccess",
                    "Đổi mật khẩu thành công."
            );

            auditLogService.log(
                    user,
                    "CHANGE_PASSWORD",
                    "ACCOUNT",
                    (long) user.getAccountId(),
                    "Changed account password",
                    request
            );

        } else {

            request.setAttribute(
                    "pwdError",
                    "Mật khẩu hiện tại không chính xác "
                    + "hoặc không thể cập nhật."
            );
        }
    }

    private void forwardWithProfile(
            HttpServletRequest request,
            HttpServletResponse response,
            User sessionUser)
            throws ServletException, IOException {

        User profile = dao.getProfileById(
                sessionUser.getAccountId()
        );

        if (profile == null || !profile.isActive()) {

            HttpSession session = request.getSession(false);

            if (session != null) {
                session.invalidate();
            }

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return;
        }

        HttpSession session = request.getSession(false);

        if (session != null) {

            session.setAttribute(
                    "loggedInUser",
                    profile
            );
        }

        request.setAttribute(
                "profileUser",
                profile
        );

        request.getRequestDispatcher("/WEB-INF/profile.jsp")
                .forward(request, response);
    }

    private User getLoggedInUser(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object value = session.getAttribute("loggedInUser");

        if (!(value instanceof User)) {
            return null;
        }

        User user = (User) value;

        return user.isActive() ? user : null;
    }

    private String trim(String value) {

        return value == null ? "" : value.trim();
    }
}