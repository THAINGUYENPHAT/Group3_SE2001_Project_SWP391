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

    private static final Logger LOGGER = Logger.getLogger(RegisterServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.getRequestDispatcher("/WEB-INF/register.jsp").forward(request, response);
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

        try {

            AccountDAO dao = new AccountDAO();

            Customer customer = new Customer();
            customer.setUsername(username);
            customer.setEmail(email);
            customer.setFullName(fullName);
            customer.setPhone(phone);

            boolean success = dao.register(customer, password);

            if (!success) {

                request.setAttribute("errorMessage", "Tên đăng nhập hoặc Email đã tồn tại!!");

                request.getRequestDispatcher("/WEB-INF/register.jsp").forward(request, response);
            } else {
                HttpSession session = request.getSession();

                session.setAttribute("logoutMessage",
                        "Đăng ký tài khoản thành công! Vui lòng đăng nhập.");

                response.sendRedirect(request.getContextPath() + "/login");
            }

        } catch (RuntimeException ex) {

            LOGGER.log(Level.SEVERE, "Lỗi đăng ký", ex);

            request.setAttribute("errorMessage", "Có lỗi hệ thống xảy ra. Vui lòng thử lại sau!");

            request.getRequestDispatcher("/WEB-INF/register.jsp").forward(request, response);
        }
    }
}
