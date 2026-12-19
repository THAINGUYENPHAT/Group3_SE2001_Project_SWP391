package controller.admin;

import dao.StockRequestDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;

@WebServlet(name = "AdminStockRequestServlet", urlPatterns = "/admin/stock-requests")
public class AdminStockRequestServlet extends HttpServlet {
    private static final Logger LOG = Logger.getLogger(AdminStockRequestServlet.class.getName());
    private static final String TOKEN = "stockRequestToken";

    private Employee admin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        Object user = session == null ? null : session.getAttribute("loggedInUser");
        if (!(user instanceof Employee) || !((Employee) user).isActive() || !((Employee) user).isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        return (Employee) user;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setHeader("Cache-Control", "no-store");
        Employee admin = admin(req, resp);
        if (admin == null) return;
        try {
            req.setAttribute("stockRequests", new StockRequestDAO().list(admin.getAccountId()));
            HttpSession session = req.getSession();
            synchronized (session) {
                if (session.getAttribute(TOKEN) == null) session.setAttribute(TOKEN, UUID.randomUUID().toString());
            }
            req.getRequestDispatcher("/WEB-INF/admin/stock-requests.jsp").forward(req, resp);
        } catch (SQLException | IllegalArgumentException ex) {
            throw new ServletException("Không tải được yêu cầu nhập kho.", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setHeader("Cache-Control", "no-store");
        Employee admin = admin(req, resp);
        if (admin == null) return;
        HttpSession session = req.getSession();
        Object token = session.getAttribute(TOKEN);
        if (!(token instanceof String) || !token.equals(req.getParameter("csrfToken"))) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        session.removeAttribute("successMessage");
        session.removeAttribute("errorMessage");
        try {
            int id = Integer.parseInt(req.getParameter("requestId"));
            if (id <= 0) throw new IllegalArgumentException("Yêu cầu không hợp lệ.");
            new StockRequestDAO().acknowledge(admin.getAccountId(), id);
            session.setAttribute("successMessage", "Đã tiếp nhận yêu cầu. Hãy cập nhật tồn kho sau khi nhập hàng.");
        } catch (IllegalArgumentException ex) {
            session.setAttribute("errorMessage", "Không thể tiếp nhận yêu cầu này.");
        } catch (SQLException ex) {
            LOG.log(Level.SEVERE, "Cannot acknowledge stock request", ex);
            session.setAttribute("errorMessage", "Không thể tiếp nhận yêu cầu. Vui lòng thử lại.");
        }
        resp.setStatus(HttpServletResponse.SC_SEE_OTHER);
        resp.setHeader("Location", resp.encodeRedirectURL(req.getContextPath() + "/admin/stock-requests"));
    }
}
