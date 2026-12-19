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
import java.util.Objects;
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

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        RefundDAO dao = new RefundDAO();
        String view = request.getParameter("view");

        try {
            if ("detail".equals(view)) {
                long refundId = Long.parseLong(request.getParameter("refundId"));

                if (refundId <= 0) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                            "Mã hoàn tiền không hợp lệ.");
                } else {
                    Refund refund = dao.getRefundById(refundId);

                    if (refund == null) {
                        response.sendError(HttpServletResponse.SC_NOT_FOUND,
                                "Không tìm thấy hồ sơ hoàn tiền.");
                    } else {
                        AdminOrderDAO orderDAO = new AdminOrderDAO();
                        HttpSession session = request.getSession(false);

                        request.setAttribute("refundCase", refund);
                        request.setAttribute("refundProduct", dao.getRefundProduct(refundId));
                        request.setAttribute("order", orderDAO.getById(refund.getOrderId()));
                        request.setAttribute("paymentTransactions", dao.getPayments(refund.getOrderId()));
                        request.setAttribute("statusLabels", OrderService.statusLabels());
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
                String keyword = Objects.toString(request.getParameter("keyword"), "").trim();
                String reason = Objects.toString(request.getParameter("reason"), "ALL");
                String status = Objects.toString(request.getParameter("status"), "ALL");

                int page;

                try {
                    page = Math.max(1, Integer.parseInt(request.getParameter("page")));
                } catch (NumberFormatException ex) {
                    page = 1;
                }

                if (reason.isBlank()) {
                    reason = "ALL";
                }

                if (status.isBlank()) {
                    status = "ALL";
                }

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
            response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                    "Mã hoàn tiền không hợp lệ.");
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
        String csrfToken = request.getParameter("csrfToken");
        Object value = session == null ? null : session.getAttribute("loggedInUser");
        if (!(value instanceof Employee)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Employee employee = (Employee) value;
        if (!employee.isActive() || !employee.isAdminOrStaff() || employee.getEmployeeId() <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (session == null || csrfToken == null
                || !csrfToken.equals(session.getAttribute("refundCsrfToken"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ.");
        } else {
            long refundId;

            try {
                refundId = Long.parseLong(request.getParameter("refundId"));
            } catch (NumberFormatException ex) {
                refundId = 0;
            }

            if (refundId <= 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                        "Mã hoàn tiền không hợp lệ.");
            } else {
                String currentStatus = request.getParameter("currentStatus");
                String newStatus = request.getParameter("newStatus");
                String referenceCode = request.getParameter("referenceCode");
                String note = request.getParameter("note");

                session.removeAttribute("refundSuccess");
                session.removeAttribute("refundError");

                try {
                    RefundDAO dao = new RefundDAO();

                    boolean updated = dao.updateRefundStatus(refundId, currentStatus,
                            newStatus, employee.getEmployeeId(), referenceCode,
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
                    session.setAttribute("refundError",
                            "Không thể cập nhật trạng thái hoàn tiền. Vui lòng thử lại.");
                }

                response.sendRedirect(request.getContextPath()
                        + "/staff/refunds?view=detail&refundId=" + refundId);
            }
        }
    }
}