package controller;

import dao.UserDAO;
import model.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.AuditLogService;

@WebServlet(name = "LoginServlet", urlPatterns = {"/login"})
public class LoginServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(LoginServlet.class.getName());
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        try {

            HttpSession session = request.getSession(false);
            if (session != null
                    && session.getAttribute("loggedInUser") != null) {

                response.sendRedirect(
                        request.getContextPath() + "/home"
                );

                return;
            }

            request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Lỗi khi tải trang đăng nhập!", e);
            request.setAttribute("errorMessage", "Có lỗi hệ thống xảy ra. Vui lòng thử lại sau!");
            request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String username = request.getParameter("username");
        String password = request.getParameter("password");

        if (username == null || username.isBlank()
                || password == null || password.isEmpty()) {

            request.setAttribute(
                    "errorMessage",
                    "Vui lòng nhập đầy đủ tên đăng nhập và mật khẩu."
            );

            request.getRequestDispatcher("/WEB-INF/login.jsp")
                    .forward(request, response);
            return;
        }

        try {

            UserDAO dao = new UserDAO();
            User user = dao.login(username, password);

            if (user == null) {

                request.setAttribute("errorMessage", "Sai tài khoản hoặc mật khẩu.");
                request.getRequestDispatcher("/WEB-INF/login.jsp")
                        .forward(request, response);
                return;
            }

            if (!user.isActive()) {

                request.setAttribute("errorMessage", "Tài khoản đã bị khóa.");
                request.getRequestDispatcher("/WEB-INF/login.jsp")
                        .forward(request, response);
                return;
            }

            HttpSession session = request.getSession();
            session.setAttribute("loggedInUser", user);
            auditLogService.log(
                    user,
                    "LOGIN_SUCCESS",
                    "USER",
                    (long) user.getUserId(),
                    "User logged in successfully",
                    request
            );

            String contextPath = request.getContextPath();

            if ("CUSTOMER".equalsIgnoreCase(user.getRoleName())) {

                response.sendRedirect(contextPath + "/home");

            } else if ("STAFF".equalsIgnoreCase(user.getRoleName())) {

                response.sendRedirect(contextPath + "/staff/dashboard");

            } else if ("ADMIN".equalsIgnoreCase(user.getRoleName())) {

                response.sendRedirect(contextPath + "/admin/dashboard");
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Lỗi trong quá trình xử lý đăng nhập!", e);
            request.setAttribute("errorMessage", "Hệ thống gặp sự cố trong quá trình đăng nhập!");
            request.getRequestDispatcher("/WEB-INF/login.jsp").forward(request, response);
        }
    }
}
