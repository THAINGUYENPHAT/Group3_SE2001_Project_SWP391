package controller.admin;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.AuditLogService;

@WebServlet(name = "AuditLogServlet", urlPatterns = {"/admin/audit-log"})
public class AuditLogServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(AuditLogServlet.class.getName());
    private final AuditLogService auditLogService = new AuditLogService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        String keyword = request.getParameter("keyword");
        String action = request.getParameter("action");
        String entityType = request.getParameter("entityType");
        String page = request.getParameter("page");

        try {
            auditLogService.getAuditLogPage(keyword, action, entityType, page)
                    .forEach(request::setAttribute);
        } catch (IllegalStateException ex) {
            LOGGER.log(Level.SEVERE, "Không tải được nhật ký hệ thống!", ex);
            request.setAttribute("auditError", "Không thể tải nhật ký hệ thống. Vui lòng thử lại.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        request.getRequestDispatcher("/WEB-INF/admin/audit-log.jsp").forward(request, response);
    }
}
