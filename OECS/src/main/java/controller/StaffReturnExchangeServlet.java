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
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;
import service.ReturnExchangeService;

@WebServlet(name = "StaffReturnExchangeServlet", urlPatterns = {"/staff/return-exchange"})
public class StaffReturnExchangeServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(StaffReturnExchangeServlet.class.getName());
    private final ReturnExchangeService returnExchangeService = new ReturnExchangeService();

    private Employee getLoggedInStaff(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        Employee staff = null;

        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login");
        } else {
            Object loggedInUser = session.getAttribute("loggedInUser");

            if (!(loggedInUser instanceof Employee)) {
                response.sendRedirect(request.getContextPath() + "/login");
            } else {
                Employee employee = (Employee) loggedInUser;

                if (!employee.isActive() || !employee.isAdminOrStaff() || employee.getEmployeeId() <= 0) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN,
                            "Bạn không có quyền quản lý trả hàng.");
                } else {
                    staff = employee;
                }
            }
        }

        return staff;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");
        Employee staff = getLoggedInStaff(request, response);

        if (staff != null) {
            HttpSession tokenSession = request.getSession();

            if (tokenSession.getAttribute("returnCsrfToken") == null) {
                tokenSession.setAttribute("returnCsrfToken", UUID.randomUUID().toString());
            }

            String contextPath = request.getContextPath();
            String view = request.getParameter("view");

            try {
                if ("detail".equals(view)) {
                    int requestId = parseRequestId(request.getParameter("id"));
                    List<Map<String, Object>> requests = returnExchangeService.getAllRequests();
                    Map<String, Object> selectedRequest = null;

                    Iterator<Map<String, Object>> iterator = requests.iterator();
                    while (selectedRequest == null && iterator.hasNext()) {
                        Map<String, Object> item = iterator.next();
                        Object id = item.get("requestId");

                        if (id instanceof Number && ((Number) id).intValue() == requestId) {
                            selectedRequest = item;
                        }
                    }

                    if (selectedRequest == null) {
                        response.sendRedirect(contextPath + "/staff/return-exchange?error=notFound");
                    } else {
                        request.setAttribute("selectedRequest", selectedRequest);

                        Map<String, Object> staffReturnDetail = returnExchangeService.getStaffRequestDetail(requestId);
                        request.setAttribute("requestItems", staffReturnDetail.get("items"));
                        dao.DeliveryDAO delivery = new dao.DeliveryDAO();
                        request.setAttribute("couriers", delivery.couriers());
                        @SuppressWarnings("unchecked")
                        List<Map<String,Object>> lines = (List<Map<String,Object>>) staffReturnDetail.get("items");
                        for (Map<String,Object> line : lines) {
                            if ("QC_FAILED".equals(line.get("itemStatus"))) {
                                int itemId = ((Number) line.get("requestProductId")).intValue();
                                line.put("delivery", delivery.latest(true, itemId));
                                line.put("deliveryHistory", delivery.history(true, itemId));
                            }
                        }
                        request.setAttribute("staffRefundSummary", staffReturnDetail);

                        HttpSession session = request.getSession(false);
                        if (session != null && Integer.valueOf(requestId).equals(
                                session.getAttribute("returnValidationRequestId"))) {
                            request.setAttribute("returnValidationError", session.getAttribute("returnValidationError"));
                            session.removeAttribute("returnValidationError");
                            session.removeAttribute("returnValidationRequestId");
                        }

                        request.getRequestDispatcher("/WEB-INF/staff/return-exchange/detail.jsp")
                                .forward(request, response);
                    }
                } else {
                    request.setAttribute("requestList", returnExchangeService.getAllRequests());
                    request.getRequestDispatcher("/WEB-INF/staff/return-exchange/list.jsp")
                            .forward(request, response);
                }
            } catch (NumberFormatException ex) {
                response.sendRedirect(contextPath + "/staff/return-exchange?error=invalidId");
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot load return requests", ex);
                throw new ServletException("Không thể tải danh sách yêu cầu trả hàng.", ex);
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Employee staff = getLoggedInStaff(request, response);

        if (staff != null) {
            if (!staff.isAdminOrStaff()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Chỉ Staff hoặc Admin được phép xử lý yêu cầu trả hàng.");
            } else {
                Object expected = request.getSession().getAttribute("returnCsrfToken");
                String actual = request.getParameter("csrfToken");

                if (!(expected instanceof String) || !expected.equals(actual)) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "Phiên làm việc không hợp lệ.");
                } else {
                    String contextPath = request.getContextPath();
                    String action = request.getParameter("action");
                    int requestId;

                    try {
                        requestId = parseRequestId(request.getParameter("id"));
                    } catch (NumberFormatException ex) {
                        requestId = -1;
                    }

                    if (requestId <= 0) {
                        response.sendRedirect(contextPath + "/staff/return-exchange?error=invalidId");
                    } else if (java.util.Set.of("sendBack","backFailed","backDelivered").contains(action == null ? "" : action)) {
                        try {
                            int itemId = Integer.parseInt(request.getParameter("requestProductId"));
                            String courier = request.getParameter("courierId");
                            new dao.DeliveryDAO().returnAction(staff.getAccountId(), requestId, itemId, action,
                                    courier == null || courier.isBlank() ? 0 : Integer.parseInt(courier), request.getParameter("reason"));
                            response.sendRedirect(detailUrl(contextPath, requestId) + "&message=deliveryUpdated");
                        } catch (IllegalArgumentException ex) {
                            request.getSession().setAttribute("returnValidationError", ex.getMessage());
                            request.getSession().setAttribute("returnValidationRequestId", requestId);
                            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
                        } catch (SQLException ex) {
                            LOGGER.log(Level.SEVERE, "Cannot update return delivery", ex);
                            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=system");
                        }
                    } else if ("receive".equals(action)) {
                        receiveProduct(request, response, staff, requestId);
                    } else if ("qcPass".equals(action) || "qcFail".equals(action)) {
                        inspectProduct(request, response, staff, requestId, "qcPass".equals(action));
                    } else if ("createRefund".equals(action)) {
                        processRefund(request, response, staff, requestId, action);
                    } else if ("approve".equals(action) || "reject".equals(action)) {
                        String newStatus = "approve".equals(action) ? "APPROVED" : "REJECTED";
                        reviewRequest(request, response, staff, requestId, newStatus);
                    } else {
                        response.sendRedirect(contextPath + "/staff/return-exchange?error=invalidAction");
                    }
                }
            }
        }
    }

    private void reviewRequest(HttpServletRequest request, HttpServletResponse response,
            Employee staff, int requestId, String newStatus) throws IOException {

        String contextPath = request.getContextPath();
        String staffNote = request.getParameter("staffNote");
        staffNote = staffNote == null ? "" : staffNote.trim();

        if (staffNote.length() > 1000) {
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
        } else if ("REJECTED".equals(newStatus) && staffNote.isEmpty()) {
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=noteRequired");
        } else {
            try {
                boolean updated = returnExchangeService.reviewRequest(
                        requestId, staff.getAccountId(), newStatus, staffNote);

                if (updated) {
                    String message = "APPROVED".equals(newStatus) ? "approved" : "rejected";
                    response.sendRedirect(detailUrl(contextPath, requestId) + "&message="
                            + URLEncoder.encode(message, StandardCharsets.UTF_8));
                } else {
                    response.sendRedirect(detailUrl(contextPath, requestId) + "&error=alreadyReviewed");
                }
            } catch (IllegalArgumentException ex) {
                LOGGER.log(Level.WARNING, "Invalid return review request", ex);
                request.getSession().setAttribute("returnValidationError", ex.getMessage());
                request.getSession().setAttribute("returnValidationRequestId", requestId);
                response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
            } catch (SQLException ex) {
                LOGGER.log(Level.SEVERE, "Cannot review return request", ex);
                response.sendRedirect(detailUrl(contextPath, requestId) + "&error=system");
            }
        }
    }

    private int parseRequestId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new NumberFormatException("Thiếu mã yêu cầu trả hàng.");
        }

        int requestId = Integer.parseInt(value.trim());

        if (requestId <= 0) {
            throw new NumberFormatException("Mã yêu cầu phải lớn hơn 0.");
        }

        return requestId;
    }

    private String detailUrl(String contextPath, int requestId) {
        return contextPath + "/staff/return-exchange?view=detail&id=" + requestId;
    }

    private void receiveProduct(HttpServletRequest request, HttpServletResponse response,
            Employee staff, int requestId) throws IOException {

        String contextPath = request.getContextPath();

        try {
            int requestProductId = parseRequestId(request.getParameter("requestProductId"));
            String note = request.getParameter("staffNote");
            boolean received = returnExchangeService.receiveReturnProduct(
                    requestId, requestProductId, staff.getAccountId(), note);

            if (received) {
                response.sendRedirect(detailUrl(contextPath, requestId) + "&message=received");
            } else {
                response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
            }
        } catch (IllegalArgumentException ex) {
            LOGGER.log(Level.WARNING, "Invalid receive return product request", ex);
            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot receive return product", ex);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=system");
        }
    }

    private void inspectProduct(HttpServletRequest request, HttpServletResponse response,
            Employee staff, int requestId, boolean passed) throws IOException {

        String contextPath = request.getContextPath();

        try {
            int requestProductId = parseRequestId(request.getParameter("requestProductId"));
            String note = request.getParameter("qcNote");
            String destination = request.getParameter("stockDestination");

            if (passed && !"GOOD".equals(destination) && !"DEFECTIVE".equals(destination)) {
                throw new IllegalArgumentException("Chọn kho bán hoặc kho lỗi trước khi xác nhận đạt QC.");
            }
            if (!passed && !"REJECT".equals(destination)) {
                throw new IllegalArgumentException("Chọn không nhập kho khi từ chối hàng trả.");
            }

            boolean restock = passed && "GOOD".equals(destination);
            boolean updated = returnExchangeService.inspectReturnProduct(
                    requestId, requestProductId, staff.getAccountId(), passed, restock, note);

            if (updated) {
                response.sendRedirect(detailUrl(contextPath, requestId) + "&message="
                        + (passed ? "qcPassed" : "qcFailed"));
            } else {
                response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
            }
        } catch (IllegalArgumentException ex) {
            LOGGER.log(Level.WARNING, "Invalid quality control request", ex);
            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot update quality control result", ex);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=system");
        }
    }

    private void processRefund(HttpServletRequest request, HttpServletResponse response,
            Employee staff, int requestId, String action) throws IOException {

        String contextPath = request.getContextPath();

        try {
            int requestProductId = parseRequestId(request.getParameter("requestProductId"));
            String referenceCode = request.getParameter("refundReference");
            String note = request.getParameter("refundNote");

            returnExchangeService.processRefund(
                    requestId, requestProductId, staff.getAccountId(), action, referenceCode, note);

            response.sendRedirect(detailUrl(contextPath, requestId) + "&message=refundCreated");
        } catch (IllegalArgumentException ex) {
            LOGGER.log(Level.WARNING, "Invalid refund request", ex);
            request.getSession().setAttribute("returnValidationError", ex.getMessage());
            request.getSession().setAttribute("returnValidationRequestId", requestId);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=invalid");
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "Cannot process refund", ex);
            response.sendRedirect(detailUrl(contextPath, requestId) + "&error=system");
        }
    }
}
