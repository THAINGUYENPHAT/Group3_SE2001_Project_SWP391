package controller.admin;

import dao.AccountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Account;
import model.Employee;
import service.AuditLogService;
import service.EmailService;
import service.PasswordResetService;

@WebServlet(name = "UserServlet", urlPatterns = {"/user"})
public class UserServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(UserServlet.class.getName());

    private final AuditLogService auditLogService = new AuditLogService();
    private final EmailService emailService = new EmailService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String view = request.getParameter("view");
        HttpSession session = request.getSession();

        if (view == null || "list".equals(view)) {
            String keyword = trim(request.getParameter("keyword"));
            String status = trim(request.getParameter("status"));
            String sort = trim(request.getParameter("sort"));

            if (sort.isEmpty()) {
                sort = "newest";
            }

            AccountDAO dao = new AccountDAO();
            List<Employee> userList = dao.getAllStaff(keyword, status, sort);

            request.setAttribute("userList", userList);
            request.setAttribute("keyword", keyword);
            request.setAttribute("status", status);
            request.setAttribute("sort", sort);
            request.setAttribute("message", session.getAttribute("message"));
            request.setAttribute("error", session.getAttribute("error"));

            session.removeAttribute("message");
            session.removeAttribute("error");

            request.getRequestDispatcher("/WEB-INF/user/list.jsp").forward(request, response);
        } else if ("create".equals(view)) {
            request.getRequestDispatcher("/WEB-INF/user/create.jsp").forward(request, response);
        } else {
            response.sendRedirect(request.getContextPath() + "/user?view=list");
        }

    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String action = request.getParameter("action");

        if ("create".equals(action)) {
            createStaff(request, response);
        } else if ("updateIdentity".equals(action)) {
            updateIdentity(request, response);
        } else if ("toggleStatus".equals(action)) {
            toggleStatus(request, response);
        } else {
            response.sendRedirect(request.getContextPath() + "/user?view=list");
        }

    }

    private void createStaff(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession();

        String username = trim(request.getParameter("username"));
        String fullName = trim(request.getParameter("fullName"));
        String email = trim(request.getParameter("email"));
        String phone = trim(request.getParameter("phone"));
        String identity = trim(request.getParameter("identityNumber"));
        if (!identity.isEmpty() && !identity.matches("[0-9]{12}")) {
            session.setAttribute("error", "Số CCCD phải gồm đúng 12 chữ số.");
            response.sendRedirect(request.getContextPath() + "/user?view=create");
            return;
        }
        if (!identity.isEmpty()) {
            try {
                if (new AccountDAO().identityNumberExists(identity)) {
                    session.setAttribute("error", "Số CCCD đã được sử dụng.");
                    response.sendRedirect(request.getContextPath() + "/user?view=create");
                    return;
                }
            } catch (java.sql.SQLException ex) {
                LOGGER.log(Level.WARNING, "Cannot check employee identity", ex);
                session.setAttribute("error", "Không thể kiểm tra số CCCD.");
                response.sendRedirect(request.getContextPath() + "/user?view=create");
                return;
            }
        }

        String role = request.getParameter("employeeRole");
        if ("COURIER".equals(role)) {
            if (fullName.isEmpty() || fullName.length() > 100
                    || (!phone.isEmpty() && !phone.matches("^0[35789][0-9]{8}$"))) {
                session.setAttribute("error", "Họ tên hoặc số điện thoại không hợp lệ.");
            } else {
                int courierId = new AccountDAO().createCourier(fullName, phone.isEmpty() ? null : phone,
                        identity.isEmpty() ? null : identity);
                if (courierId > 0) {
                    auditLogService.log((Account) session.getAttribute("loggedInUser"), "CREATE_COURIER",
                            "EMPLOYEE", (long) courierId, "Created courier profile", request);
                    session.setAttribute("message", "Đã thêm nhân viên giao hàng.");
                    response.sendRedirect(request.getContextPath() + "/user?view=list");
                    return;
                }
                session.setAttribute("error", "Không thể thêm nhân viên giao hàng.");
            }
            response.sendRedirect(request.getContextPath() + "/user?view=create");
            return;
        }
        boolean created = false;

        if (!username.matches("[A-Za-z0-9_]{4,20}")) {
            session.setAttribute("error", "Tên đăng nhập phải có từ 4 đến 20 ký tự, "
                    + "chỉ gồm chữ cái, số và dấu gạch dưới.");
        } else if (fullName.isEmpty() || fullName.length() > 100) {
            session.setAttribute("error", "Họ tên phải có từ 1 đến 100 ký tự.");
        } else if (email.length() > 100
                || !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            session.setAttribute("error", "Email không hợp lệ.");
        } else if (!phone.isEmpty() && !phone.matches("^0[35789]\\d{8}$")) {
            session.setAttribute("error", "Số điện thoại không hợp lệ.");
        } else {
            try {
                AccountDAO dao = new AccountDAO();
                if (dao.checkAccountExist(username, email)) {
                    session.setAttribute("error", "Username hoặc Email đã tồn tại!");
                } else {
                    Employee staff = new Employee();
                    staff.setUsername(username);
                    staff.setFullName(fullName);
                    staff.setEmail(email);
                    staff.setPhone(phone.isEmpty() ? null : phone);

                    if (role != null && !"STAFF".equals(role) && !"COURIER".equals(role)) {
                        session.setAttribute("error", "Vai trò nhân viên không hợp lệ.");
                        response.sendRedirect(request.getContextPath() + "/user?view=create");
                        return;
                    }
                    staff.setRoleId(2);
                    staff.setIdentityNumber(identity.isEmpty() ? null : identity);

                    String temporaryPassword = UUID.randomUUID().toString() + UUID.randomUUID().toString();
                    created = dao.createStaff(staff, temporaryPassword);

                    if (!created) {
                        session.setAttribute("error", "Tạo tài khoản thất bại!");
                    }
                }
            } catch (Exception ex) {
                LOGGER.log(Level.SEVERE, "Lỗi khi tạo tài khoản nhân viên", ex);
                session.setAttribute("error", "Lỗi khi tạo tài khoản!");
            }
        }

        if (created) {
            boolean emailSent = false;

            try {
                PasswordResetService passwordResetService = new PasswordResetService();
                String token = passwordResetService.createResetToken(email, 24 * 60);

                if (token != null) {
                    String setupLink = buildResetLink(request, token);
                    emailSent = emailService.sendAccountSetupEmail(email, setupLink);
                }
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Tài khoản đã tạo nhưng không gửi được email", ex);
            }

            if (emailSent) {
                session.setAttribute("message", "Tạo tài khoản thành công! "
                        + "Liên kết thiết lập mật khẩu đã được gửi đến email người dùng.");
            } else {
                session.setAttribute("message", "Tài khoản đã được tạo, "
                        + "nhưng không thể gửi email thiết lập mật khẩu.");
            }

            try {
                Account createdUser = new AccountDAO().findByEmail(email);
                Account loggedInUser = (Account) session.getAttribute("loggedInUser");
                Long createdAccountId = createdUser != null ? (long) createdUser.getAccountId() : null;

                auditLogService.log(loggedInUser, "CREATE_STAFF", "ACCOUNT", createdAccountId,
                        "Created new employee account: " + username, request);
            } catch (Exception ex) {
                LOGGER.log(Level.WARNING, "Không thể ghi Audit Log tạo tài khoản", ex);
            }

            response.sendRedirect(request.getContextPath() + "/user?view=list");
        } else {
            response.sendRedirect(request.getContextPath() + "/user?view=create");
        }
    }

    private void updateIdentity(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession();
        String identity = trim(request.getParameter("identityNumber"));
        try {
            int employeeId = Integer.parseInt(request.getParameter("employeeId"));
            if (employeeId <= 0 || !identity.matches("[0-9]{12}")) {
                session.setAttribute("error", "Số CCCD phải gồm đúng 12 chữ số.");
            } else if (new AccountDAO().updateEmployeeIdentity(employeeId, identity)) {
                session.setAttribute("message", "Đã cập nhật CCCD nhân viên.");
                try {
                    auditLogService.log((Account) session.getAttribute("loggedInUser"), "UPDATE_EMPLOYEE_IDENTITY",
                            "EMPLOYEE", (long) employeeId, "Updated employee identity number", request);
                } catch (Exception ex) {
                    LOGGER.log(Level.WARNING, "Cannot log employee identity update", ex);
                }
            } else {
                session.setAttribute("error", "Không tìm thấy nhân viên phù hợp.");
            }
        } catch (NumberFormatException ex) {
            session.setAttribute("error", "Mã nhân viên không hợp lệ.");
        } catch (java.sql.SQLException ex) {
            if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                session.setAttribute("error", "Số CCCD đã được sử dụng.");
            } else {
                LOGGER.log(Level.WARNING, "Cannot update employee identity", ex);
                session.setAttribute("error", "Không thể cập nhật CCCD.");
            }
        }
        response.sendRedirect(request.getContextPath() + "/user?view=list");
    }

    private void toggleStatus(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession();

        try {
            int accountId = Integer.parseInt(request.getParameter("id"));
            String activeParam = request.getParameter("active");

            if (accountId <= 0
                    || (!"true".equalsIgnoreCase(activeParam) && !"false".equalsIgnoreCase(activeParam))) {
                session.setAttribute("error", "Thông tin tài khoản không hợp lệ.");
            } else {
                boolean active = Boolean.parseBoolean(activeParam);
                Account loggedInUser = (Account) session.getAttribute("loggedInUser");

                if (!active && loggedInUser.getAccountId() == accountId) {
                    session.setAttribute("error", "Không thể khóa tài khoản đang đăng nhập!");
                } else {
                    AccountDAO dao = new AccountDAO();
                    Account selectedUser = dao.getAccountById(accountId);

                    if (selectedUser == null) {
                        session.setAttribute("error", "Không tìm thấy tài khoản!");
                    } else if (!(selectedUser instanceof Employee)
                            || (!((Employee) selectedUser).isStaff() && !((Employee) selectedUser).isCourier())) {
                        session.setAttribute("error", "Chỉ được phép cập nhật nhân viên vận hành hoặc giao hàng.");
                    } else if (selectedUser.isActive() == active) {
                        session.setAttribute("error", active
                                ? "Tài khoản này đang hoạt động."
                                : "Tài khoản này đã bị khóa.");
                    } else {
                        boolean success = dao.updateAccountStatus(accountId, active);

                        if (success) {
                            session.setAttribute("message", active ? "Đã kích hoạt nhân viên!"
                                    : "Đã ngừng hoạt động nhân viên!");

                            try {
                                auditLogService.log(loggedInUser, active ? "UNLOCK_USER" : "LOCK_USER",
                                        "ACCOUNT", (long) accountId,
                                        (active ? "Unlocked" : "Locked") + " user account: "
                                        + (selectedUser instanceof Employee && ((Employee) selectedUser).isCourier()
                                                ? ((Employee) selectedUser).getFullName() : selectedUser.getUsername()), request);
                            } catch (Exception ex) {
                                LOGGER.log(Level.WARNING, "Không thể ghi Audit Log cập nhật tài khoản", ex);
                            }
                        } else {
                            session.setAttribute("error",
                                "Không thể cập nhật trạng thái. Vui lòng kiểm tra lại danh sách.");
                        }
                    }
                }
            }
        } catch (IllegalArgumentException ex) {
            session.setAttribute("error", "Thông tin tài khoản không hợp lệ.");
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Lỗi cập nhật trạng thái tài khoản", ex);
            session.setAttribute("error", "Lỗi khi cập nhật trạng thái tài khoản!");
        }

        response.sendRedirect(request.getContextPath() + "/user?view=list");
    }

    private String buildResetLink(HttpServletRequest request, String token) {
        StringBuilder url = new StringBuilder();

        url.append(request.getScheme()).append("://").append(request.getServerName());

        int port = request.getServerPort();
        boolean defaultHttpPort = "http".equals(request.getScheme()) && port == 80;
        boolean defaultHttpsPort = "https".equals(request.getScheme()) && port == 443;

        if (!defaultHttpPort && !defaultHttpsPort) {
            url.append(":").append(port);
        }

        url.append(request.getContextPath()).append("/reset-password?token=")
                .append(URLEncoder.encode(token, StandardCharsets.UTF_8));

        return url.toString();
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
