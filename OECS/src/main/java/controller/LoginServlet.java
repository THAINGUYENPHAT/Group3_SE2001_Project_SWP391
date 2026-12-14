package controller;

import dao.AccountDAO;
import model.Account;
import model.Customer;
import model.Employee;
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

@WebServlet(name = "LoginServlet", urlPatterns = {"/login"})
public class LoginServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(LoginServlet.class.getName());

    private final AuditLogService auditLogService
            = new AuditLogService();

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session != null
                && session.getAttribute("loggedInUser") instanceof Account) {

            Account user = (Account) session.getAttribute("loggedInUser");

            response.sendRedirect(
                    request.getContextPath() + destination(user)
            );

            return;
        }

        if (session != null
                && session.getAttribute("errorMessage") != null) {

            request.setAttribute(
                    "errorMessage",
                    session.getAttribute("errorMessage")
            );

            session.removeAttribute("errorMessage");
        }

        request.getRequestDispatcher("/WEB-INF/login.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String username = request.getParameter("username");
        String password = request.getParameter("password");

        if (username == null || username.isBlank()
                || password == null || password.isEmpty()) {

            showError(
                    request,
                    response,
                    "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu."
            );

            return;
        }

        if (password.length() < 6) {
            showError(request, response, "Mật khẩu phải có ít nhất 6 ký tự.");
            return;
        }

        try {

            AccountDAO dao = new AccountDAO();

            Account user = dao.login(username, password);

            if (user == null) {

                showError(
                        request,
                        response,
                        "Sai tài khoản hoặc mật khẩu."
                );

                return;
            }

            if (!user.isActive()) {

                showError(
                        request,
                        response,
                        "Tài khoản đã bị khóa."
                );

                return;
            }

            if (!(user instanceof Customer)
                    && (!(user instanceof Employee) || !((Employee) user).isAdminOrStaff())) {

                showError(
                        request,
                        response,
                        "Tài khoản không có quyền hợp lệ."
                );

                return;
            }

            HttpSession session = request.getSession();

            request.changeSessionId();

            session.setAttribute("loggedInUser", user);
            session.removeAttribute("redirectUrl");

            if (!auditLogService.log(
                    user,
                    "LOGIN_SUCCESS",
                    "ACCOUNT",
                    (long) user.getAccountId(),
                    "User logged in successfully",
                    request)) {

                LOGGER.warning("Không ghi được Audit Log đăng nhập.");
            }

            response.sendRedirect(
                    request.getContextPath() + destination(user)
            );

        } catch (RuntimeException ex) {

            LOGGER.log(Level.SEVERE, "Lỗi đăng nhập", ex);

            showError(
                    request,
                    response,
                    "Hệ thống gặp sự cố trong quá trình đăng nhập!"
            );
        }
    }

    private String destination(Account user) {

        if (user instanceof Employee && ((Employee) user).isAdmin()) {
            return "/admin/dashboard";
        }

        if (user instanceof Employee && ((Employee) user).isStaff()) {
            return "/staff/dashboard";
        }

        return "/home";
    }

    private void showError(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws ServletException, IOException {

        request.setAttribute("errorMessage", message);

        request.getRequestDispatcher("/WEB-INF/login.jsp")
                .forward(request, response);
    }
}
