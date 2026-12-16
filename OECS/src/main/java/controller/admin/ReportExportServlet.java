package controller.admin;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;
import model.SalesReport;
import service.AuditLogService;
import service.ExcelReportExporter;
import service.PdfReportExporter;
import service.ReportService;
import service.ReportService.Range;

@WebServlet(name = "ReportExportServlet", urlPatterns = "/admin/report/export")
public class ReportExportServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(ReportExportServlet.class.getName());
    private static final String FONT_REGULAR = "/WEB-INF/fonts/NotoSans-Regular.ttf";
    private static final String FONT_BOLD = "/WEB-INF/fonts/NotoSans-Bold.ttf";

    private final AuditLogService auditLogService = new AuditLogService();
    private final ReportService reportService = new ReportService();
    private final ExcelReportExporter excelExporter = new ExcelReportExporter();
    private final PdfReportExporter pdfExporter = new PdfReportExporter();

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
                String format = request.getParameter("format");
                format = format == null || format.trim().isEmpty()
                        ? "excel" : format.trim().toLowerCase(Locale.ROOT);
                if (!"excel".equals(format) && !"pdf".equals(format)) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Định dạng xuất không hợp lệ.");
                } else {
                    Range range = null;
                    try {
                        range = ReportService.parseRange(
                                request.getParameter("startDate"), request.getParameter("endDate"));
                    } catch (IllegalArgumentException ex) {
                        response.sendError(HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
                    }

                    if (range != null) {
                        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                            SalesReport report = reportService.loadRevenueReport(range.start, range.end);
                            boolean pdf = "pdf".equals(format);
                            if (pdf) {
                                try (InputStream regular = getServletContext().getResourceAsStream(FONT_REGULAR);
                                        InputStream bold = getServletContext().getResourceAsStream(FONT_BOLD)) {
                                    pdfExporter.write(output, range, report, regular, bold);
                                }
                            } else {
                                excelExporter.write(output, range, report);
                            }

                            auditExport(admin, request, format, range);
                            response.setContentType(pdf ? "application/pdf"
                                    : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                            response.setHeader("Content-Disposition",
                                    "attachment; filename=\"OECS_BaoCaoDoanhThu." + (pdf ? "pdf" : "xlsx") + "\"");
                            response.setContentLengthLong(output.size());
                            output.writeTo(response.getOutputStream());
                        } catch (Exception ex) {
                            LOGGER.log(Level.SEVERE, "Lỗi xuất báo cáo OECS", ex);
                            if (!response.isCommitted()) {
                                response.reset();
                                throw new ServletException("Không thể xuất báo cáo.", ex);
                            } else {
                                throw new IOException("Lỗi khi xuất báo cáo.", ex);
                            }
                        }
                    }
                }
            }
        }
    }

    private void auditExport(Employee user, HttpServletRequest request,
            String format, Range range) throws ServletException {
        String description = "Generated revenue report for download as "
                + format.toUpperCase(Locale.ROOT) + " from " + range.start + " to " + range.end;
        if (!auditLogService.log(user, "EXPORT_REPORT", "REPORT", null, description, request)) {
            throw new ServletException("Không thể ghi nhật ký xuất báo cáo. Vui lòng thử lại.");
        }
    }
}
