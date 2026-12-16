package controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import model.Account;
import model.Employee;
import service.ReturnExchangeService;

@WebServlet(
        name = "StaffReturnExchangeServlet",
        urlPatterns = {"/staff/return-exchange"}
)
public class StaffReturnExchangeServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(
                    StaffReturnExchangeServlet.class.getName());

    private final ReturnExchangeService returnExchangeService
            = new ReturnExchangeService();

    // =====================================================
    // 1. KIEM TRA QUYEN STAFF
    // =====================================================
    private Employee getLoggedInStaff(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {
            response.sendRedirect(
                    request.getContextPath() + "/login");
            return null;
        }

        Object loggedInUser
                = session.getAttribute("loggedInUser");

        if (!(loggedInUser instanceof Employee)) {
            response.sendRedirect(
                    request.getContextPath() + "/login");
            return null;
        }

        Employee staff = (Employee) loggedInUser;

        if (!staff.isActive()
                || !staff.isAdminOrStaff()
                || staff.getEmployeeId() <= 0) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền quản lý trả hàng.");
            return null;
        }

        return staff;
    }

    // =====================================================
    // 2. HIEN THI DANH SACH / CHI TIET RETURN
    // =====================================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Employee staff = getLoggedInStaff(request, response);

        if (staff == null) {
            return;
        }
        HttpSession tokenSession = request.getSession();

        if (tokenSession.getAttribute("returnCsrfToken") == null) {

            tokenSession.setAttribute(
                    "returnCsrfToken",
                    java.util.UUID.randomUUID().toString()
            );
        }
        String contextPath = request.getContextPath();
        String view = request.getParameter("view");

        try {

            // Xem chi tiet mot yeu cau tra hang.
            if ("detail".equals(view)) {

                int requestId = parseRequestId(
                        request.getParameter("id"));

                List<Map<String, Object>> requests
                        = returnExchangeService.getAllRequests();

                Map<String, Object> selectedRequest = null;

                for (Map<String, Object> item : requests) {

                    Object id = item.get("requestId");

                    if (id instanceof Number
                            && ((Number) id).intValue() == requestId) {

                        selectedRequest = item;
                        break;
                    }
                }

                if (selectedRequest == null) {

                    response.sendRedirect(
                            contextPath
                            + "/staff/return-exchange?error=notFound");

                    return;
                }

                request.setAttribute(
                        "selectedRequest",
                        selectedRequest
                );

                Map<String, Object> staffReturnDetail
                        = returnExchangeService.getStaffRequestDetail(requestId);

                request.setAttribute(
                        "requestItems",
                        staffReturnDetail.get("items")
                );

                request.setAttribute(
                        "staffRefundSummary",
                        staffReturnDetail
                );

                HttpSession session = request.getSession(false);
                if (session != null && Integer.valueOf(requestId).equals(
                        session.getAttribute("returnValidationRequestId"))) {
                    request.setAttribute("returnValidationError",
                            session.getAttribute("returnValidationError"));
                    session.removeAttribute("returnValidationError");
                    session.removeAttribute("returnValidationRequestId");
                }

                request.getRequestDispatcher(
                        "/WEB-INF/staff/return-exchange/detail.jsp"
                ).forward(request, response);

                return;
            }

            // Xem danh sach tat ca yeu cau tra hang.
            request.setAttribute(
                    "requestList",
                    returnExchangeService.getAllRequests()
            );

            request.getRequestDispatcher(
                    "/WEB-INF/staff/return-exchange/list.jsp"
            ).forward(request, response);

        } catch (NumberFormatException ex) {

            response.sendRedirect(
                    contextPath
                    + "/staff/return-exchange?error=invalidId"
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot load return requests",
                    ex
            );

            throw new ServletException(
                    "Không thể tải danh sách yêu cầu trả hàng.",
                    ex
            );
        }
    }

    // =====================================================
    // 3. STAFF DUYET / TU CHOI RETURN
    // =====================================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Employee staff = getLoggedInStaff(request, response);

        if (staff == null) {
            return;
        }
        // BR-19 / BR-22: Admin chỉ được xem, không được thay đổi Return.
        if (!staff.isStaff()) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Staff được phép xử lý yêu cầu trả hàng.");
            return;
        }

        Object expected = request.getSession()
                .getAttribute("returnCsrfToken");

        String actual = request.getParameter("csrfToken");

        if (!(expected instanceof String)
                || !expected.equals(actual)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Phiên làm việc không hợp lệ."
            );

            return;
        }
        String contextPath = request.getContextPath();
        String action = request.getParameter("action");

        int requestId;

        try {

            requestId = parseRequestId(
                    request.getParameter("id"));

        } catch (NumberFormatException ex) {

            response.sendRedirect(
                    contextPath
                    + "/staff/return-exchange?error=invalidId"
            );

            return;
        }
// Xác nhận đã nhận sản phẩm trả lại.
        if ("receive".equals(action)) {

            receiveProduct(
                    request,
                    response,
                    staff,
                    requestId
            );

            return;
        }

// Kiểm tra chất lượng sản phẩm.
        if ("qcPass".equals(action)
                || "qcFail".equals(action)) {

            inspectProduct(
                    request,
                    response,
                    staff,
                    requestId,
                    "qcPass".equals(action)
            );

            return;
        }

        if ("createRefund".equals(action)) {
            processRefund(request, response, staff, requestId, action);
            return;
        }
        // Chi cho phep duyet hoac tu choi Return.
        String newStatus;

        if ("approve".equals(action)) {

            newStatus = "APPROVED";

        } else if ("reject".equals(action)) {

            newStatus = "REJECTED";

        } else {

            response.sendRedirect(
                    contextPath
                    + "/staff/return-exchange?error=invalidAction"
            );

            return;
        }

        String staffNote
                = request.getParameter("staffNote");

        staffNote = staffNote == null
                ? ""
                : staffNote.trim();

        // Gioi han do dai phu hop voi DB.
        if (staffNote.length() > 1000) {

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=invalid"
            );

            return;
        }

        // Tu choi bat buoc co ly do.
        if ("REJECTED".equals(newStatus)
                && staffNote.isEmpty()) {

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=noteRequired"
            );

            return;
        }

        try {

            boolean updated
                    = returnExchangeService.reviewRequest(
                            requestId,
                            staff.getAccountId(),
                            newStatus,
                            staffNote
                    );

            if (!updated) {

                response.sendRedirect(
                        detailUrl(contextPath, requestId)
                        + "&error=alreadyReviewed"
                );

                return;
            }

            // Giu ma thong bao cu de tuong thich JSP.
            String message
                    = "APPROVED".equals(newStatus)
                    ? "approved"
                    : "rejected";

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&message="
                    + URLEncoder.encode(
                            message,
                            StandardCharsets.UTF_8
                    )
            );

        } catch (IllegalArgumentException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Invalid return review request",
                    ex
            );

            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=invalid"
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot review return request",
                    ex
            );

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=system"
            );
        }
    }

    // =====================================================
    // 4. KIEM TRA MA YEU CAU
    // =====================================================
    private int parseRequestId(String value) {

        if (value == null || value.trim().isEmpty()) {
            throw new NumberFormatException(
                    "Thiếu mã yêu cầu trả hàng.");
        }

        int requestId = Integer.parseInt(value.trim());

        if (requestId <= 0) {
            throw new NumberFormatException(
                    "Mã yêu cầu phải lớn hơn 0.");
        }

        return requestId;
    }

    // =====================================================
    // 5. TAO DUONG DAN CHI TIET RETURN
    // =====================================================
    private String detailUrl(
            String contextPath,
            int requestId) {

        return contextPath
                + "/staff/return-exchange?view=detail&id="
                + requestId;
    }

    private void receiveProduct(
            HttpServletRequest request,
            HttpServletResponse response,
            Employee staff,
            int requestId)
            throws IOException {

        String contextPath = request.getContextPath();

        try {

            int requestProductId = parseRequestId(
                    request.getParameter("requestProductId")
            );

            String note = request.getParameter("staffNote");

            boolean received
                    = returnExchangeService.receiveReturnProduct(
                            requestId,
                            requestProductId,
                            staff.getAccountId(),
                            note
                    );

            if (!received) {

                response.sendRedirect(
                        detailUrl(contextPath, requestId)
                        + "&error=invalid"
                );

                return;
            }

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&message=received"
            );

        } catch (IllegalArgumentException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Invalid receive return product request",
                    ex
            );

            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=invalid"
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot receive return product",
                    ex
            );

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=system"
            );
        }
    }

    private void inspectProduct(
            HttpServletRequest request,
            HttpServletResponse response,
            Employee staff,
            int requestId,
            boolean passed)
            throws IOException {

        String contextPath = request.getContextPath();

        try {

            int requestProductId = parseRequestId(
                    request.getParameter("requestProductId")
            );

            String note = request.getParameter("qcNote");

            String destination = request.getParameter("stockDestination");
            if (passed && !"GOOD".equals(destination) && !"DEFECTIVE".equals(destination)) {
                throw new IllegalArgumentException("Chọn kho bán hoặc kho lỗi trước khi xác nhận đạt QC.");
            }
            if (!passed && destination != null && !destination.isBlank()) {
                throw new IllegalArgumentException("Chọn không nhập kho khi từ chối hàng trả.");
            }
            boolean restock = passed && "GOOD".equals(destination);

            boolean updated
                    = returnExchangeService.inspectReturnProduct(
                            requestId,
                            requestProductId,
                            staff.getAccountId(),
                            passed,
                            restock,
                            note
                    );

            if (!updated) {

                response.sendRedirect(
                        detailUrl(contextPath, requestId)
                        + "&error=invalid"
                );

                return;
            }

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&message="
                    + (passed ? "qcPassed" : "qcFailed")
            );

        } catch (IllegalArgumentException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Invalid quality control request",
                    ex
            );

            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=invalid"
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot update quality control result",
                    ex
            );

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=system"
            );
        }
    }

    private void processRefund(
            HttpServletRequest request,
            HttpServletResponse response,
            Employee staff,
            int requestId,
            String action)
            throws IOException {

        String contextPath = request.getContextPath();

        try {

            int requestProductId = parseRequestId(
                    request.getParameter("requestProductId")
            );

            String referenceCode = request.getParameter(
                    "refundReference"
            );

            String note = request.getParameter(
                    "refundNote"
            );

            returnExchangeService.processRefund(
                    requestId,
                    requestProductId,
                    staff.getAccountId(),
                    action,
                    referenceCode,
                    note
            );

            response.sendRedirect(
                    detailUrl(contextPath, requestId) + "&message=refundCreated"
            );

        } catch (IllegalArgumentException ex) {

            LOGGER.log(
                    Level.WARNING,
                    "Invalid refund request",
                    ex
            );

            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=invalid"
            );

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot process refund",
                    ex
            );

            response.sendRedirect(
                    detailUrl(contextPath, requestId)
                    + "&error=system"
            );
        }
    }
}
