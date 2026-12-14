package controller;

import dao.DashboardDAO;
import dao.RefundDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import model.Employee;
import service.OrderService;

@WebServlet(name = "StaffDashboardServlet", urlPatterns = "/staff/dashboard")
public class StaffDashboardServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedInUser");
        if (value == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        if (!(value instanceof Employee)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Employee user = (Employee) value;
        if (!user.isActive() || !user.isStaff() || user.getEmployeeId() <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Staff được truy cập bảng công việc.");
            return;
        }

        String filter = request.getParameter("status");
        filter = filter == null ? "ALL" : filter.toUpperCase(Locale.ROOT);
        if (!"PENDING_CONFIRMATION".equals(filter) && !"CANCEL_REQUEST".equals(filter)) {
            filter = "ALL";
        }
        try {
            Map<String, Object> data = new DashboardDAO().getStaffDashboard(filter);
            data.forEach(request::setAttribute);
            request.setAttribute("refundCaseCount", new RefundDAO().getSummary().get("total"));
            request.setAttribute("selectedStatus", filter);
            request.setAttribute("statusLabels", OrderService.statusLabels());
            request.getRequestDispatcher("/WEB-INF/slidebar/staff-dashboard.jsp")
                    .forward(request, response);
        } catch (IllegalStateException ex) {
            throw new ServletException("Không thể tải công việc của Staff từ SQL Server.", ex);
        }
    }
}
