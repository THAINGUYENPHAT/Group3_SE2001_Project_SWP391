package controller.admin;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;
import model.SalesReport;
import service.ReportService;
import service.ReportService.Range;

@WebServlet(name = "ReportServlet", urlPatterns = "/admin/report")
public class ReportServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(ReportServlet.class.getName());
    private final ReportService reportService = new ReportService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedInUser");

        if (!(value instanceof Employee)) {
            response.sendRedirect(request.getContextPath() + "/login");
        } else {
            Employee admin = (Employee) value;
            if (!admin.isActive() || !admin.isAdmin()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Chỉ Admin được phép truy cập báo cáo.");
            } else {
                String start = request.getParameter("startDate");
                String end = request.getParameter("endDate");
                String filterError = null;
                Range range = null;
                try {
                    range = ReportService.parseRange(start, end);
                    start = range.start.toString();
                    end = range.end.toString();
                } catch (IllegalArgumentException ex) {
                    filterError = ex.getMessage();
                }

                request.setAttribute("startDate", start);
                request.setAttribute("endDate", end);
                request.setAttribute("filterError", filterError);
                if (range != null) {
                    try {
                        SalesReport data = reportService.loadRevenueReport(range.start, range.end);
                        request.setAttribute("grossRevenue", data.getGrossRevenue());
                        request.setAttribute("refundAmount", data.getRefundAmount());
                        request.setAttribute("totalRevenue", data.getRevenue());
                        request.setAttribute("revenueOrders", data.getRevenueOrders());
                        request.setAttribute("revenueByDate", data.getRevenueByDate());
                    } catch (RuntimeException ex) {
                        LOGGER.log(Level.SEVERE, "Error loading Report page", ex);
                        request.setAttribute("reportError",
                                "Không thể tải số liệu lúc này. Vui lòng thử lại.");
                    }
                }
                request.getRequestDispatcher("/WEB-INF/admin/report.jsp").forward(request, response);
            }
        }
    }
}
