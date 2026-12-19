package controller.admin;

import jakarta.servlet.http.HttpSession;
import dao.DashboardDAO;
import dao.StockRequestDAO;
import java.sql.SQLException;
import model.OrderStatistics;
import service.ReportService;
import service.ReportService.Range;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import model.Employee;

@WebServlet(name = "DashboardServlet", urlPatterns = "/admin/dashboard")
public class AdminDashboardServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof Employee)) {

            response.sendRedirect(
                    request.getContextPath() + "/login");

            return;
        }

        Employee loggedInUser = (Employee) value;

        if (!loggedInUser.isActive()
                || !loggedInUser.isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin được phép truy cập báo cáo.");

            return;
        }
        Range range;
        String dateError = null;
        try {
            try {
                request.setAttribute("pendingStockRequests", new StockRequestDAO().pendingCount(loggedInUser.getAccountId()));
            } catch (SQLException | IllegalArgumentException ex) {
                request.setAttribute("stockRequestCountUnavailable", true);
            }
            range = ReportService.parseRange(request.getParameter("startDate"),
                    request.getParameter("endDate"));
        } catch (IllegalArgumentException e) {
            dateError = e.getMessage();
            range = ReportService.parseRange(null, null);
        }

        try {
            boolean byMonth = "month".equals(request.getParameter("groupBy"));
            DashboardDAO dashboardDAO = new DashboardDAO();
            OrderStatistics data = dashboardDAO.getOrderStatistics(range.start, range.end, byMonth);
            Map<String, Integer> stock = dashboardDAO.getCurrentStockStatistics();
            Map<String, Integer> processing = dashboardDAO.getProcessingOrderStatistics();

            request.setAttribute("totalRevenue", data.getRevenue());
            request.setAttribute("totalOrders", data.getTotalOrders());
            request.setAttribute("completedOrders", data.getCompletedOrders());
            request.setAttribute("cancelledOrders", data.getCancelledOrders());
            request.setAttribute("customerCancelledOrders", data.getCustomerCancelledOrders());
            request.setAttribute("staffCancelledOrders", data.getStaffCancelledOrders());
            request.setAttribute("deliveryCancelledOrders", data.getDeliveryCancelledOrders());
            request.setAttribute("groupBy", byMonth ? "month" : "day");
            request.setAttribute("revenueByDate", data.getRevenueByPeriod());
            processing.forEach(request::setAttribute);
            stock.forEach(request::setAttribute);
            request.setAttribute("topSellingProducts", data.getTopProducts());
            request.setAttribute("lowStockProducts", dashboardDAO.getLowStockProducts());
            request.setAttribute("startDate", range.start.toString());
            request.setAttribute("endDate", range.end.toString());
            request.setAttribute("dateError", dateError);
            request.getRequestDispatcher("/WEB-INF/slidebar/admin-dashboard.jsp").forward(request, response);
        } catch (IllegalStateException e) {
            throw new ServletException("Không thể tải thống kê Dashboard từ SQL Server.", e);
        }
    }
}
