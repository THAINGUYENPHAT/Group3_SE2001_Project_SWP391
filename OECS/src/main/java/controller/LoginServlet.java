package controller;

import dao.AccountDAO;
import model.Account;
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
import model.Account;
import model.Employee;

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

        request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String username = request.getParameter("username");
        String password = request.getParameter("password");

        try {
            if (username == null || username.isBlank()
                    || password == null || password.isEmpty()) {

                request.setAttribute("errorMessage", "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu.");

            } else if (password.length() < 6) {

                request.setAttribute("errorMessage", "Mật khẩu phải có ít nhất 6 ký tự.");

            } else {
                AccountDAO dao = new AccountDAO();
                Account account = dao.login(username, password);

                if (account == null) {
                    request.setAttribute("errorMessage", "Sai tài khoản hoặc mật khẩu.");
                    request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);

                } else if (!account.isActive()) {
                    request.setAttribute("errorMessage", "Tài khoản đã bị khóa.");
                    request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);

                } else {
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

                    if (account instanceof Employee) {
                        Employee employee = (Employee) account;

                        if (employee.isAdmin()) {
                            response.sendRedirect(request.getContextPath() + "/admin/dashboard");
                        } else if (employee.isStaff()) {
                            response.sendRedirect(request.getContextPath() + "/staff/dashboard");
                        }
                    } else {
                        response.sendRedirect(request.getContextPath() + "/home");
                    }
                }
            }
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi đăng nhập", ex);

            request.setAttribute("errorMessage", "Hệ thống gặp sự cố trong quá trình đăng nhập!");

            request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);
        }
    }
}
