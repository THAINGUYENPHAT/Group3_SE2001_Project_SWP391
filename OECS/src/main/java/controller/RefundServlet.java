package controller;

import dao.AdminOrderDAO;
import dao.RefundDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;
import model.Refund;
import service.OrderService;

@WebServlet(name = "RefundServlet", urlPatterns = "/staff/refunds")
public class RefundServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(RefundServlet.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        RefundDAO dao = new RefundDAO();
        String view = request.getParameter("view");

        try {
            if ("detail".equals(view)) {
                long refundId = Long.parseLong(request.getParameter("refundId"));
                if (refundId <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã hoàn tiền không hợp lệ.");
                } else {
                    Refund refund = dao.getRefundById(refundId);
                    if (refund == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy hồ sơ hoàn tiền.");
                    } else {
                        AdminOrderDAO orderDAO = new AdminOrderDAO();
                        request.setAttribute("refundCase", refund);
                        request.setAttribute("refundProduct", dao.getRefundProduct(refundId));
                        request.setAttribute("order", orderDAO.getById(refund.getOrderId()));
                        request.setAttribute("paymentTransactions", dao.getPayments(refund.getOrderId()));
                        request.setAttribute("statusLabels", OrderService.statusLabels());

                        HttpSession session = request.getSession(false);
                        request.setAttribute("refundSuccess", session.getAttribute("refundSuccess"));
                        request.setAttribute("refundError", session.getAttribute("refundError"));
                        session.removeAttribute("refundSuccess");
                        session.removeAttribute("refundError");
                        if (session.getAttribute("refundCsrfToken") == null) {
                            session.setAttribute("refundCsrfToken", UUID.randomUUID().toString());
                        }
                        request.getRequestDispatcher("/WEB-INF/refund/detail.jsp").forward(request, response);
                    }
                }
            } else {
                String keyword = request.getParameter("keyword");
                String reason = request.getParameter("reason");
                String status = request.getParameter("status");
                int page = positiveInt(request.getParameter("page"), 1);
                keyword = keyword == null ? "" : keyword.trim();
                reason = reason == null || reason.isBlank() ? "ALL" : reason;
                status = status == null || status.isBlank() ? "ALL" : status;
                if (keyword.length() > 100) {
                    keyword = keyword.substring(0, 100);
                }
                request.setAttribute("refundSummary", dao.getRefundSummary());
                dao.getRefunds(keyword, reason, status, page).forEach(request::setAttribute);
                request.setAttribute("keyword", keyword);
                request.setAttribute("reasonFilter", reason);
                request.setAttribute("statusFilter", status);
                request.getRequestDispatcher("/WEB-INF/refund/list.jsp").forward(request, response);
            }
        } catch (NumberFormatException ex) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã hoàn tiền không hợp lệ.");
        } catch (IllegalStateException ex) {
            throw new ServletException("Không tải được dữ liệu hoàn tiền.", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession(false);
        Employee employee = (Employee) session.getAttribute("loggedInUser");
        String csrfToken = request.getParameter("csrfToken");

        if (csrfToken == null || !csrfToken.equals(session.getAttribute("refundCsrfToken"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ.");
        } else {
            long refundId;

            try {
                refundId = Long.parseLong(request.getParameter("refundId"));
            } catch (NumberFormatException ex) {
                refundId = -1;
            }

            if (refundId <= 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã hoàn tiền không hợp lệ.");
            } else {
                String currentStatus = request.getParameter("currentStatus");
                String newStatus = request.getParameter("newStatus");
                String referenceCode = request.getParameter("referenceCode");
                String note = request.getParameter("note");

                session.removeAttribute("refundSuccess");
                session.removeAttribute("refundError");

                try {
                    RefundDAO dao = new RefundDAO();

                    boolean updated = dao.updateRefundStatus(
                            refundId, currentStatus, newStatus,
                            employee.getEmployeeId(), referenceCode,
                            note, request.getRemoteAddr());

                    if (updated) {
                        session.setAttribute("refundSuccess", "Cập nhật trạng thái hoàn tiền thành công.");
                    } else {
                        session.setAttribute("refundError", "Hồ sơ hoàn tiền không tồn tại hoặc đã thay đổi.");
                    }

                } catch (IllegalArgumentException ex) {
                    session.setAttribute("refundError", ex.getMessage());
                } catch (SQLException | IllegalStateException ex) {
                    LOGGER.log(Level.SEVERE, "Lỗi cập nhật trạng thái hoàn tiền", ex);
                    session.setAttribute("refundError", "Không thể cập nhật trạng thái hoàn tiền. Vui lòng thử lại.");
                }

                response.sendRedirect(request.getContextPath()
                        + "/staff/refunds?view=detail&refundId=" + refundId);
            }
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
