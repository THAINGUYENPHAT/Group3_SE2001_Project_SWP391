package controller;

import dao.AccountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Account;
import model.Customer;

@WebServlet(name = "StaffCustomerServlet", urlPatterns = {"/staff/customers"})
public class StaffCustomerServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(StaffCustomerServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        String view = request.getParameter("view");

        try {
            if (view == null || "list".equals(view)) {
                showCustomerList(request, response);
            } else if ("detail".equals(view)) {
                showCustomerDetail(request, response);
            }
        } catch (IllegalStateException ex) {
            LOGGER.log(Level.SEVERE, "Lỗi truy vấn thông tin khách hàng!", ex);

            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Không thể tải thông tin khách hàng. Vui lòng thử lại sau.");
        }
    }

    private void showCustomerList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String keyword = Objects.toString(request.getParameter("keyword"), "").trim();
        String status = Objects.toString(request.getParameter("status"), "").trim();
        String sort = Objects.toString(request.getParameter("sort"), "").trim();

        if (!"active".equals(status) && !"locked".equals(status)) {
            status = "";
        }

        if (!"oldest".equals(sort) && !"username_asc".equals(sort)
                && !"username_desc".equals(sort)) {
            sort = "newest";
        }

        AccountDAO dao = new AccountDAO();
        List<Customer> customerList = dao.getAllCustomers(keyword, status, sort);

        List<Customer> allCustomers = keyword.isEmpty() && status.isEmpty()
                ? customerList : dao.getAllCustomers("", "", "newest");

        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);
        int registeredToday = 0;
        int registeredThisMonth = 0;

        for (Customer customer : allCustomers) {
            LocalDate registered = customer.getCreatedAt().toLocalDateTime().toLocalDate();
            if (!registered.isBefore(monthStart) && !registered.isAfter(today)) {
                registeredThisMonth++;
                if (registered.equals(today)) {
                    registeredToday++;
                }
            }
        }

        request.setAttribute("totalCustomers", allCustomers.size());
        request.setAttribute("registeredToday", registeredToday);
        request.setAttribute("registeredThisMonth", registeredThisMonth);

        request.setAttribute("customerList", customerList);
        request.setAttribute("keyword", keyword);
        request.setAttribute("status", status);
        request.setAttribute("sort", sort);

        request.getRequestDispatcher("/WEB-INF/staff/customer/list.jsp").forward(request, response);
    }

    private void showCustomerDetail(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        int accountId;

        try {
            accountId = Integer.parseInt(request.getParameter("id"));
        } catch (NumberFormatException ex) {
            accountId = 0;
        }

        if (accountId <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                    "Mã tài khoản không hợp lệ.");
        } else {
            AccountDAO dao = new AccountDAO();
            Account account = dao.getAccountById(accountId);

            if (!(account instanceof Customer)) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND,
                        "Không tìm thấy khách hàng.");
            } else {
                request.setAttribute("customer", (Customer) account);
                request.getRequestDispatcher("/WEB-INF/staff/customer/detail.jsp").forward(request, response);
            }
        }
    }
}
