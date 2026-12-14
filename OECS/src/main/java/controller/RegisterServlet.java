package controller;

import dao.AccountDAO;
import model.Customer;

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
import java.util.regex.Pattern;

@WebServlet(name = "RegisterServlet", urlPatterns = {"/register"})
public class RegisterServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(RegisterServlet.class.getName());

    private static final String USERNAME_REGEX = "^[A-Za-z0-9_]{4,20}$";

    private static final String EMAIL_REGEX
            = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";

    private static final String PHONE_REGEX = "^0\\d{8,9}$";

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.getRequestDispatcher("/WEB-INF/register.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String username = Objects.toString(request.getParameter("username"), "").trim();
        String fullName = Objects.toString(request.getParameter("fullName"), "").trim();
        String email = Objects.toString(request.getParameter("email"), "").trim();
        String phone = Objects.toString(request.getParameter("phone"), "").trim();

        String password = request.getParameter("password");
        String confirmPassword = request.getParameter("confirmPassword");

        request.setAttribute("username", username);
        request.setAttribute("fullName", fullName);
        request.setAttribute("email", email);
        request.setAttribute("phone", phone);

        if (!Pattern.matches(USERNAME_REGEX, username)) {
            request.setAttribute("errorMessage",
                    "Tên đăng nhập phải có 4-20 ký tự chữ, số hoặc dấu gạch dưới.");

        } else if (fullName.isEmpty() || fullName.length() > 100) {
            request.setAttribute("errorMessage",
                    "Họ và tên là bắt buộc, tối đa 100 ký tự.");

        } else if (email.length() > 100 || !Pattern.matches(EMAIL_REGEX, email)) {
            request.setAttribute("errorMessage",
                    "Email không đúng định dạng!");

        } else if (!Pattern.matches(PHONE_REGEX, phone)) {
            request.setAttribute("errorMessage",
                    "Số điện thoại phải gồm 9-10 chữ số và bắt đầu bằng 0!");

        } else if (password == null || password.length() < 6) {
            request.setAttribute("errorMessage",
                    "Mật khẩu phải chứa ít nhất 6 ký tự!");

        } else if (confirmPassword == null || !password.equals(confirmPassword)) {
            request.setAttribute("errorMessage",
                    "Mật khẩu xác nhận không khớp!");

        } else {
            try {
                AccountDAO dao = new AccountDAO();

                if (dao.checkAccountExist(username, email)) {
                    request.setAttribute("errorMessage",
                            "Tên đăng nhập hoặc Email đã tồn tại!");

                } else {
                    Customer customer = new Customer();
                    customer.setUsername(username);
                    customer.setEmail(email);
                    customer.setFullName(fullName);
                    customer.setPhone(phone);

                    boolean success = dao.register(customer, password);

                    if (success) {
                        HttpSession session = request.getSession();

                        session.setAttribute("logoutMessage",
                                "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");

                        response.sendRedirect(request.getContextPath() + "/login");
                        return;

                    } else {
                        request.setAttribute("errorMessage",
                                "Đăng ký thất bại. Vui lòng thử lại!");
                    }
                }

            } catch (RuntimeException ex) {
                LOGGER.log(Level.SEVERE, "Lỗi đăng ký", ex);

                request.setAttribute("errorMessage",
                        "Có lỗi hệ thống xảy ra. Vui lòng thử lại sau!");
            }
        }

        request.getRequestDispatcher("/WEB-INF/register.jsp")
                .forward(request, response);
    }
}