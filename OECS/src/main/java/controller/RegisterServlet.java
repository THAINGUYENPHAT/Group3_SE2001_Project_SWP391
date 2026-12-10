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
import java.util.regex.Pattern;

@WebServlet(name = "RegisterServlet", urlPatterns = {"/register"})
public class RegisterServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(RegisterServlet.class.getName());

    private static final String USERNAME_REGEX
            = "^[A-Za-z0-9_]{4,20}$";

    private static final String EMAIL_REGEX
            = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private static final String PHONE_REGEX
            = "^0\\d{8,9}$";

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        if (redirectIfLoggedIn(request, response)) {
            return;
        }

        request.getRequestDispatcher("/WEB-INF/register.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        if (redirectIfLoggedIn(request, response)) {
            return;
        }

        String username = trim(request.getParameter("username"));
        String fullName = trim(request.getParameter("fullName"));
        String email = trim(request.getParameter("email"));
        String phone = trim(request.getParameter("phone"));

        String password = request.getParameter("password");

        String confirmPassword
                = request.getParameter("confirmPassword");

        request.setAttribute("username", username);
        request.setAttribute("fullName", fullName);
        request.setAttribute("email", email);
        request.setAttribute("phone", phone);

        // Validate username
        if (!Pattern.matches(USERNAME_REGEX, username)) {

            showError(
                    request,
                    response,
                    "Tên đăng nhập phải có 4-20 ký tự chữ, số hoặc dấu gạch dưới."
            );

            return;
        }

        // Validate full name
        if (fullName.isEmpty() || fullName.length() > 100) {

            showError(
                    request,
                    response,
                    "Họ và tên là bắt buộc, tối đa 100 ký tự."
            );

            return;
        }

        // Validate email
        if (email.length() > 100
                || !Pattern.matches(EMAIL_REGEX, email)) {

            showError(
                    request,
                    response,
                    "Email không đúng định dạng!"
            );

            return;
        }

        // Validate phone
        if (!Pattern.matches(PHONE_REGEX, phone)) {

            showError(
                    request,
                    response,
                    "Số điện thoại phải gồm 9-10 chữ số và bắt đầu bằng 0!"
            );

            return;
        }

        // Validate confirm password
        if (password == null
                || confirmPassword == null
                || !password.equals(confirmPassword)) {

            showError(
                    request,
                    response,
                    "Mật khẩu xác nhận không khớp!"
            );

            return;
        }

        // Validate password length
        if (password.length() < 6) {

            showError(
                    request,
                    response,
                    "Mật khẩu phải chứa ít nhất 6 ký tự!"
            );

            return;
        }

        try {

            UserDAO dao = new UserDAO();

            if (dao.checkUserExist(username, email)) {

                showError(
                        request,
                        response,
                        "Tên đăng nhập hoặc Email đã tồn tại!"
                );

                return;
            }

            boolean success = dao.register(
                    username,
                    email,
                    password,
                    phone,
                    fullName
            );

            if (success) {

                HttpSession session = request.getSession();

                session.setAttribute(
                        "logoutMessage",
                        "Đăng ký tài khoản thành công! Vui lòng đăng nhập."
                );

                response.sendRedirect(
                        request.getContextPath() + "/login"
                );

            } else {

                showError(
                        request,
                        response,
                        "Đăng ký thất bại. Vui lòng thử lại!"
                );
            }

        } catch (RuntimeException ex) {

            LOGGER.log(Level.SEVERE, "Lỗi đăng ký", ex);

            showError(
                    request,
                    response,
                    "Có lỗi hệ thống xảy ra. Vui lòng thử lại sau!"
            );
        }
    }

    private boolean redirectIfLoggedIn(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null
                || !(session.getAttribute("loggedInUser") instanceof User)) {

            return false;
        }

        User user = (User) session.getAttribute("loggedInUser");

        String path;

        if (user.isAdmin()) {

            path = "/admin/dashboard";

        } else if (user.isStaff()) {

            path = "/admin/orders";

        } else {

            path = "/home";
        }

        response.sendRedirect(
                request.getContextPath() + path
        );

        return true;
    }

    private String trim(String value) {

        return value == null ? "" : value.trim();
    }

    private void showError(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws ServletException, IOException {

        request.setAttribute("errorMessage", message);

        request.getRequestDispatcher("/WEB-INF/register.jsp")
                .forward(request, response);
    }
}