package controller;

import dao.AccountDAO;
import model.Account;
import service.AuditLogService;

import dao.AddressDAO;
import model.Address;
import model.Customer;
import model.Employee;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Objects;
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

    private final AccountDAO dao = new AccountDAO();

    private final AddressDAO addressDAO = new AddressDAO();

    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession(false);

        Account user = (Account) session.getAttribute("loggedInUser");

        Account profile = dao.getAccountById(user.getAccountId());

        if (profile == null || !profile.isActive()) {

            session.invalidate();

            response.sendRedirect(request.getContextPath() + "/login");
        } else {

            session.setAttribute("loggedInUser", profile);

            request.setAttribute("profileUser", profile);

            if (profile instanceof Customer) {
                try {
                    Address defaultAddress = addressDAO.getDefaultAddress(profile.getAccountId());
                    request.setAttribute("defaultAddress", defaultAddress);

                } catch (SQLException ex) {
                    LOGGER.log(Level.SEVERE, "Lỗi lấy địa chỉ mặc định", ex);
                    throw new ServletException("Không thể tải địa chỉ mặc định.", ex);
                }
            }

            request.getRequestDispatcher("/WEB-INF/profile.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession(false);

        Account user = (Account) session.getAttribute("loggedInUser");

        String action = request.getParameter("action");

        try {

            if ("updateProfile".equals(action)) {

                updateProfile(request, user);

            } else if ("changePassword".equals(action)) {

                changePassword(request, user);

            } else {

                request.setAttribute("profileError", "Thao tác không hợp lệ.");
            }

        } catch (Exception ex) {

            LOGGER.log(Level.SEVERE, "Lỗi xử lý Profile", ex);

            request.setAttribute("profileError", "Có lỗi hệ thống. Vui lòng thử lại."
            );
        }

        Account profile = dao.getAccountById(user.getAccountId());

        if (profile == null || !profile.isActive()) {

            session.invalidate();

            response.sendRedirect(request.getContextPath() + "/login");
        } else {

            session.setAttribute("loggedInUser", profile);

            request.setAttribute("profileUser", profile);

            if (profile instanceof Customer) {
                try {
                    Address defaultAddress = addressDAO.getDefaultAddress(profile.getAccountId());
                    request.setAttribute("defaultAddress", defaultAddress);

                } catch (SQLException ex) {
                    LOGGER.log(Level.SEVERE, "Lỗi lấy địa chỉ mặc định", ex);
                    throw new ServletException("Không thể tải địa chỉ mặc định.", ex);
                }
            }

            request.getRequestDispatcher("/WEB-INF/profile.jsp").forward(request, response);
        }
    }

    private void updateProfile(HttpServletRequest request, Account user)
            throws SQLException {

        String email = Objects.toString(request.getParameter("email"), "").trim();
        String phone = Objects.toString(request.getParameter("phone"), "").trim();
        String fullName = Objects.toString(request.getParameter("fullName"), "").trim();

        String address = user.isCustomer() ? Objects.toString(request.getParameter("address"), "").trim() : null;

        if (email.length() > 100 || !email.matches(EMAIL_REGEX)) {
            request.setAttribute("profileError", "Email không hợp lệ.");
        } else if (!phone.matches(PHONE_REGEX)) {
            request.setAttribute("profileError",
                    "Số điện thoại phải gồm 10 chữ số "
                    + "và bắt đầu bằng 03, 05, 07, 08 hoặc 09.");
        } else if (fullName.isEmpty() || fullName.length() > 100) {
            request.setAttribute("profileError", "Họ và tên là bắt buộc, tối đa 100 ký tự.");
        } else {

            int accountId = user.getAccountId();

            if (!email.equalsIgnoreCase(user.getEmail())
                    && dao.checkAccountExist("", email)) {

                request.setAttribute("profileError", "Email này đã được sử dụng.");

            } else {

                boolean profileUpdated = false;

                if (user instanceof Customer) {
                    Customer customer = (Customer) user;
                    customer.setFullName(fullName);
                    customer.setEmail(email);
                    customer.setPhone(phone);

                    profileUpdated = dao.updateCustomerProfile(customer);

                } else if (user instanceof Employee) {
                    Employee employee = (Employee) user;
                    employee.setFullName(fullName);
                    employee.setEmail(email);
                    employee.setPhone(phone);

                    profileUpdated = dao.updateEmployeeProfile(employee);
                }

                boolean addressUpdated = true;

                if (user instanceof Customer && !address.isEmpty()) {
                    Customer customer = (Customer) user;

                    try {
                        Address defaultAddress = addressDAO.getDefaultAddress(accountId);

                        if (defaultAddress != null) {
                            addressUpdated = addressDAO.updateAddress(
                                    defaultAddress.getAddressId(),
                                    accountId,
                                    fullName,
                                    phone,
                                    address);
                        } else {
                            int addressId = addressDAO.insertAddress(
                                    accountId,
                                    fullName,
                                    phone,
                                    address);

                            addressUpdated = addressId > 0
                                    && addressDAO.setDefaultAddress(addressId, accountId);
                        }

                    } catch (SQLException | RuntimeException ex) {
                        LOGGER.log(Level.SEVERE, "Lỗi cập nhật địa chỉ", ex);
                        addressUpdated = false;
                    }
                }

                if (profileUpdated && addressUpdated) {

                    request.setAttribute("profileSuccess",
                            "Cập nhật thông tin cá nhân thành công.");

                } else {

                    request.setAttribute("profileError",
                            "Cập nhật thông tin cá nhân thất bại. Vui lòng thử lại.");
                }
            }
        }
    }

    private void changePassword(HttpServletRequest request, Account user) {

        String oldPassword = request.getParameter("oldPassword");

        String newPassword = request.getParameter("newPassword");

        String confirmPassword = request.getParameter("confirmPassword");

        if (oldPassword == null || oldPassword.isEmpty()) {

            request.setAttribute("pwdError", "Vui lòng nhập mật khẩu hiện tại.");
        } else {

            if (newPassword == null || !newPassword.equals(confirmPassword)) {

                request.setAttribute("pwdError", "Mật khẩu xác nhận không trùng khớp.");
            } else {

                if (newPassword.length() < 6 || newPassword.length() > 128) {

                    request.setAttribute("pwdError", "Mật khẩu mới phải có từ 6 đến 128 ký tự.");
                } else {

                    if (oldPassword.equals(newPassword)) {

                        request.setAttribute("pwdError", "Mật khẩu mới phải khác mật khẩu hiện tại.");
                    } else {

                        boolean changed = dao.changePassword(user.getAccountId(), oldPassword, newPassword);

                        if (changed) {

                            request.setAttribute("pwdSuccess", "Đổi mật khẩu thành công.");

                            auditLogService.log(
                                    user,
                                    "CHANGE_PASSWORD",
                                    "ACCOUNT",
                                    (long) user.getAccountId(),
                                    "Changed account password",
                                    request);

                        } else {

                            request.setAttribute("pwdError", "Mật khẩu hiện tại không chính xác hoặc không thể cập nhật.");
                        }
                    }
                }
            }
        }
    }
}
