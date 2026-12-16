package controller;

import dao.AccountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Account;
import model.Customer;
import model.Employee;

import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(name = "StaffCustomerServlet", urlPatterns = {"/staff/customers"})
public class StaffCustomerServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(StaffCustomerServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {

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

    private void showCustomerList(HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {

        String keyword = trim(request.getParameter("keyword"));
        String status = trim(request.getParameter("status"));
        String sort = trim(request.getParameter("sort"));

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
                ? customerList
                : dao.getAllCustomers("", "", "newest");

        int totalCustomers = allCustomers.size();
        int activeCustomers = 0;

        for (Customer customer : allCustomers) {
            if (customer.isActive()) {
                activeCustomers++;
            }
        }

        request.setAttribute("totalCustomers", totalCustomers);
        request.setAttribute("activeCustomers", activeCustomers);
        request.setAttribute("lockedCustomers", totalCustomers - activeCustomers);

        request.setAttribute("customerList", customerList);
        request.setAttribute("keyword", keyword);
        request.setAttribute("status", status);
        request.setAttribute("sort", sort);

        request.getRequestDispatcher("/WEB-INF/staff/customer/list.jsp")
                .forward(request, response);
    }

    private void showCustomerDetail(HttpServletRequest request,
            HttpServletResponse response) throws ServletException, IOException {

        int accountId;

        try {
            accountId = Integer.parseInt(request.getParameter("id"));
            if (accountId <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                    "Mã tài khoản không hợp lệ.");
            return;
        }

        AccountDAO dao = new AccountDAO();
        Account account = dao.getAccountById(accountId);

        if (!(account instanceof Customer)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND,
                    "Không tìm thấy khách hàng.");
            return;
        }

        request.setAttribute("customer", (Customer) account);
        request.getRequestDispatcher("/WEB-INF/staff/customer/detail.jsp")
                .forward(request, response);
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
