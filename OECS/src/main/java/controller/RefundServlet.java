package controller;

import dao.RefundDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;
import model.Employee;
import service.OrderService;

@WebServlet(name = "RefundServlet", urlPatterns = "/staff/refunds")
public class RefundServlet extends HttpServlet {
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
        if (!user.isActive() || !user.isAdminOrStaff()
                || user.getEmployeeId() <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Chỉ Staff/Admin được đối soát hoàn tiền.");
            return;
        }
        try {
            request.setAttribute("statusLabels", OrderService.statusLabels());
            if ("detail".equals(request.getParameter("view"))) {
                int orderId = positiveInt(request.getParameter("orderId"), -1);
                if (orderId <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn không hợp lệ.");
                    return;
                }
                RefundDAO dao = new RefundDAO();
                Map<String, Object> refundCase = dao.getCase(orderId);
                if (refundCase == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Đơn hàng không thuộc danh sách đối soát hiện tại.");
                    return;
                }
                request.setAttribute("refundCase", refundCase);
                request.setAttribute("paymentTransactions", dao.getPayments(orderId));
                request.setAttribute("approvedReturns", dao.getApprovedReturns(orderId));
                request.getRequestDispatcher("/WEB-INF/refund/detail.jsp").forward(request, response);
                return;
            }
            String keyword = request.getParameter("keyword");
            keyword = keyword == null ? "" : keyword.trim();
            if (keyword.length() > 100) keyword = keyword.substring(0, 100);
            String reason = RefundDAO.normalizeReason(request.getParameter("reason"));
            RefundDAO dao = new RefundDAO();
            request.setAttribute("refundSummary", dao.getSummary());
            dao.getCases(keyword, reason, positiveInt(request.getParameter("page"), 1))
                    .forEach(request::setAttribute);
            request.setAttribute("keyword", keyword);
            request.setAttribute("reasonFilter", reason);
            request.getRequestDispatcher("/WEB-INF/refund/list.jsp").forward(request, response);
        } catch (IllegalStateException ex) {
            throw new ServletException("Không tải được dữ liệu đối soát hoàn tiền.", ex);
        }
    }

    private int positiveInt(String value, int fallback) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
