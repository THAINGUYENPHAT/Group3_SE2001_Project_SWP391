package controller;

import dao.AccountDAO;
import model.Account;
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
        String errorMessage = null;

        try {
            if (username == null || username.isBlank()
                    || password == null || password.isEmpty()) {

                errorMessage = "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.";

            } else if (password.length() < 6) {

                errorMessage = "Mật khẩu phải có ít nhất 6 ký tự.";

            } else {

                AccountDAO dao = new AccountDAO();
                Account account = dao.login(username, password);

                if (account == null) {

                    errorMessage = "Sai tài khoản hoặc mật khẩu.";

                } else if (!account.isActive()) {

                    errorMessage = "Tài khoản đã bị khóa.";

                } else {

                    String redirectPath = null;

                    if (account instanceof Employee) {

                        Employee employee = (Employee) account;

                        if (employee.isAdmin()) {

                            redirectPath = "/admin/dashboard";

                        } else if (employee.isStaff()) {

                            redirectPath = "/staff/dashboard";

                        } else {

                            errorMessage = "Vai trò tài khoản không hợp lệ.";
                        }

                    } else {

                        redirectPath = "/home";
                    }

                    if (redirectPath != null) {

                        HttpSession session = request.getSession();
                        request.changeSessionId();

                        session.setAttribute("loggedInUser", account);

                        if (!auditLogService.log(
                                account,
                                "LOGIN_SUCCESS",
                                "ACCOUNT",
                                (long) account.getAccountId(),
                                "User logged in successfully",
                                request)) {

                            LOGGER.warning("Không ghi được Audit Log đăng nhập.");
                        }

                        response.sendRedirect(
                                request.getContextPath() + redirectPath);
                    }
                }
            }

        } catch (RuntimeException ex) {

            LOGGER.log(Level.SEVERE, "Lỗi đăng nhập", ex);

            errorMessage = "Hệ thống gặp sự cố trong quá trình đăng nhập!";
        }

        if (errorMessage != null) {

            request.setAttribute("errorMessage", errorMessage);

            request.getRequestDispatcher("/WEB-INF/login.jsp")
                    .forward(request, response);
        }
    }
}
