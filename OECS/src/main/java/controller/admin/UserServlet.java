package controller.admin;

import dao.AccountDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import model.Account;

import service.AuditLogService;
import service.EmailService;
import service.PasswordResetService;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import java.util.List;
import java.util.UUID;

import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;

@WebServlet(
        name = "UserServlet",
        urlPatterns = {"/user"}
)
public class UserServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(UserServlet.class.getName());

    private final AuditLogService auditLogService
            = new AuditLogService();

    private final PasswordResetService passwordResetService
            = new PasswordResetService();

    private final EmailService emailService
            = new EmailService();

    // =====================================================
    // 1. CHECK PERMISSION
    // =====================================================
    private boolean checkPermission(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null : session.getAttribute("loggedInUser");

        if (!(value instanceof Employee)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }

        Employee loggedInUser = (Employee) value;

        if (!loggedInUser.isActive() || !loggedInUser.isAdmin()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền quản lý tài khoản.");
            return false;
        }

        return true;
    }

    // =====================================================
    // 2. DO GET
    // =====================================================
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        if (!checkPermission(request, response)) {
            return;
        }

        String view = request.getParameter("view");
        AccountDAO dao = new AccountDAO();
        HttpSession session = request.getSession();

        if (view == null || "list".equals(view)) {

            String keyword = trim(request.getParameter("keyword"));
            String status = trim(request.getParameter("status"));
            String sort = trim(request.getParameter("sort"));

            if (sort.isEmpty()) {
                sort = "newest";
            }

            List<Employee> userList = dao.getAllStaff(keyword, status, sort);

            request.setAttribute("userList", userList);
            request.setAttribute("keyword", keyword);
            request.setAttribute("status", status);
            request.setAttribute("sort", sort);

            request.setAttribute("message", session.getAttribute("message"));
            request.setAttribute("error", session.getAttribute("error"));

            session.removeAttribute("message");
            session.removeAttribute("error");

            request.getRequestDispatcher("/WEB-INF/user/list.jsp")
                    .forward(request, response);

        } else if ("create".equals(view)) {

            request.getRequestDispatcher("/WEB-INF/user/create.jsp")
                    .forward(request, response);

        } else {
            redirectToList(request, response);
        }
    }

    // =====================================================
    // 3. DO POST
    // =====================================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        if (!checkPermission(request, response)) {
            return;
        }

        String action = request.getParameter("action");

        if ("create".equals(action)) {

            createStaff(request, response);

        } else if ("toggleStatus".equals(action)) {

            toggleStatus(request, response);

        } else {

            redirectToList(request, response);
        }
    }

    // =====================================================
    // 4. CREATE EMPLOYEE ACCOUNT
    // =====================================================
    private void createStaff(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        AccountDAO dao = new AccountDAO();

        HttpSession session = request.getSession();

        String username = trim(
                request.getParameter("username")
        );

        String fullName = trim(
                request.getParameter("fullName")
        );

        String email = trim(
                request.getParameter("email")
        );

        String phone = trim(
                request.getParameter("phone")
        );

        // Validate username.
        if (!username.matches("[A-Za-z0-9_]{4,20}")) {

            session.setAttribute(
                    "error",
                    "Tên đăng nhập phải có từ 4 đến 20 ký tự, "
                    + "chỉ gồm chữ cái, số và dấu gạch dưới."
            );

            redirectToCreate(request, response);
            return;
        }

        // Validate full name.
        if (fullName.isEmpty()
                || fullName.length() > 100) {

            session.setAttribute(
                    "error",
                    "Họ tên phải có từ 1 đến 100 ký tự."
            );

            redirectToCreate(request, response);
            return;
        }

        // Validate email.
        if (email.length() > 100
                || !email.matches(
                        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {

            session.setAttribute(
                    "error",
                    "Email không hợp lệ."
            );

            redirectToCreate(request, response);
            return;
        }

        // Validate phone.
        if (!phone.isEmpty()
                && !phone.matches("^0[35789]\\d{8}$")) {

            session.setAttribute(
                    "error",
                    "Số điện thoại không hợp lệ."
            );

            redirectToCreate(request, response);
            return;
        }

        // Create account.
        try {

            if (dao.checkAccountExist(username, email)) {

                session.setAttribute(
                        "error",
                        "Username hoặc Email đã tồn tại!"
                );

                redirectToCreate(request, response);
                return;
            }

            Employee staff = new Employee();

            staff.setUsername(username);
            staff.setFullName(fullName);
            staff.setEmail(email);
            staff.setPhone(phone.isEmpty() ? null : phone);
            staff.setRoleId(2);

            // Generate temporary password.
            String temporaryPassword
                    = UUID.randomUUID().toString()
                    + UUID.randomUUID().toString();

            boolean success = dao.createStaff(
                    staff,
                    temporaryPassword
            );

            if (!success) {

                session.setAttribute(
                        "error",
                        "Tạo tài khoản thất bại!"
                );

                redirectToCreate(request, response);
                return;
            }

        } catch (Exception ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi khi tạo tài khoản nhân viên",
                    ex
            );

            session.setAttribute(
                    "error",
                    "Lỗi khi tạo tài khoản!"
            );

            redirectToCreate(request, response);
            return;
        }

        // Account has already been created.
        // Create password setup token and send email.
        boolean emailSent = false;

        try {

            String token
                    = passwordResetService.createResetToken(
                            email,
                            24 * 60
                    );

            if (token != null) {

                String setupLink = buildResetLink(
                        request,
                        token
                );

                emailSent
                        = emailService.sendAccountSetupEmail(
                                email,
                                setupLink
                        );
            }

        } catch (Exception ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Tài khoản đã tạo nhưng không gửi được email",
                    ex
            );
        }

        if (emailSent) {

            session.setAttribute(
                    "message",
                    "Tạo tài khoản thành công! "
                    + "Liên kết thiết lập mật khẩu "
                    + "đã được gửi đến email người dùng."
            );

        } else {

            session.setAttribute(
                    "message",
                    "Tài khoản đã được tạo, "
                    + "nhưng không thể gửi email "
                    + "thiết lập mật khẩu."
            );
        }

        // Audit log.
        try {

            Account createdUser = dao.findByEmail(email);

            Account loggedInUser = (Account) session.getAttribute(
                    "loggedInUser"
            );

            Long createdAccountId = createdUser != null
                    ? (long) createdUser.getAccountId()
                    : null;

            auditLogService.log(
                    loggedInUser,
                    "CREATE_USER",
                    "ACCOUNT",
                    createdAccountId,
                    "Created new employee account: " + username,
                    request
            );

        } catch (Exception ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Không thể ghi Audit Log tạo tài khoản",
                    ex
            );
        }

        redirectToList(request, response);
    }

    // =====================================================
    // 5. LOCK / UNLOCK ACCOUNT
    // =====================================================
    private void toggleStatus(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        AccountDAO dao = new AccountDAO();

        HttpSession session = request.getSession();

        try {

            int accountId = Integer.parseInt(
                    request.getParameter("id")
            );

            String activeParam = request.getParameter(
                    "active"
            );

            if (accountId <= 0
                    || (!"true".equalsIgnoreCase(activeParam)
                    && !"false".equalsIgnoreCase(activeParam))) {

                throw new IllegalArgumentException(
                        "Thông tin tài khoản không hợp lệ."
                );
            }

            boolean active = Boolean.parseBoolean(
                    activeParam
            );

            Account loggedInUser = (Account) session.getAttribute(
                    "loggedInUser"
            );

            // Cannot lock own account.
            if (!active
                    && loggedInUser.getAccountId() == accountId) {

                session.setAttribute(
                        "error",
                        "Không thể khóa tài khoản đang đăng nhập!"
                );

                redirectToList(request, response);
                return;
            }

            // Find account.
            Account selectedUser = dao.getAccountById(accountId);

            if (selectedUser == null) {
                session.setAttribute("error", "Không tìm thấy tài khoản!");
                redirectToList(request, response);
                return;
            }

            if (!(selectedUser instanceof Employee)
                    || !((Employee) selectedUser).isStaff()) {

                session.setAttribute("error",
                        "Chỉ được phép khóa hoặc mở khóa tài khoản Staff.");

                redirectToList(request, response);
                return;
            }

            // Update account status.
            boolean success = dao.updateAccountStatus(
                    accountId,
                    active
            );

            if (success) {

                session.setAttribute(
                        "message",
                        active
                                ? "Mở khóa tài khoản thành công!"
                                : "Khóa tài khoản thành công!"
                );

                try {

                    auditLogService.log(
                            loggedInUser,
                            active ? "UNLOCK_USER" : "LOCK_USER",
                            "ACCOUNT",
                            (long) accountId,
                            (active ? "Unlocked" : "Locked")
                            + " user account: "
                            + selectedUser.getUsername(),
                            request
                    );

                } catch (Exception ex) {

                    LOGGER.log(
                            Level.WARNING,
                            "Không thể ghi Audit Log cập nhật tài khoản",
                            ex
                    );
                }

            } else {

                session.setAttribute(
                        "error",
                        "Cập nhật trạng thái tài khoản thất bại!"
                );
            }

        } catch (IllegalArgumentException ex) {

            session.setAttribute(
                    "error",
                    "Thông tin tài khoản không hợp lệ."
            );

        } catch (Exception ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Lỗi cập nhật trạng thái tài khoản",
                    ex
            );

            session.setAttribute(
                    "error",
                    "Lỗi khi cập nhật trạng thái tài khoản!"
            );
        }

        redirectToList(request, response);
    }

    // =====================================================
    // 6. BUILD RESET PASSWORD LINK
    // =====================================================
    private String buildResetLink(
            HttpServletRequest request,
            String token) {

        StringBuilder url = new StringBuilder();

        url.append(request.getScheme())
                .append("://")
                .append(request.getServerName());

        int port = request.getServerPort();

        boolean defaultHttpPort
                = "http".equals(request.getScheme())
                && port == 80;

        boolean defaultHttpsPort
                = "https".equals(request.getScheme())
                && port == 443;

        if (!defaultHttpPort && !defaultHttpsPort) {

            url.append(":").append(port);
        }

        url.append(request.getContextPath())
                .append("/reset-password?token=")
                .append(
                        URLEncoder.encode(
                                token,
                                StandardCharsets.UTF_8
                        )
                );

        return url.toString();
    }

    // =====================================================
    // 7. REDIRECT HELPERS
    // =====================================================
    private void redirectToList(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/user?view=list"
        );
    }

    private void redirectToCreate(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/user?view=create"
        );
    }

    private String trim(String value) {

        return value == null ? "" : value.trim();
    }
}
