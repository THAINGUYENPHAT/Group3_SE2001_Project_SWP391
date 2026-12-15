package controller;

import dao.StaffReviewDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import model.Employee;

@WebServlet(name = "StaffReviewServlet", urlPatterns = {"/staff/reviews"})
public class StaffReviewServlet extends HttpServlet {

    // =========================================
    // 1. KIEM TRA QUYEN STAFF / ADMIN
    // =========================================

    private Employee getStaff(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        // Chua dang nhap
        if (session == null
                || !(session.getAttribute("loggedInUser") instanceof Employee)) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        Employee user = (Employee) session.getAttribute("loggedInUser");

        // Chi Staff va Admin duoc truy cap
        if (!user.isActive()
                || !user.isAdminOrStaff()
                || user.getEmployeeId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền truy cập."
            );

            return null;
        }

        return user;
    }

    // =========================================
    // 2. TAO CSRF TOKEN
    // =========================================

    private String ensureToken(HttpSession session) {

        String token = (String) session.getAttribute("reviewCsrfToken");

        if (token == null) {

            token = UUID.randomUUID().toString();

            session.setAttribute("reviewCsrfToken", token);
        }

        return token;
    }

    // =========================================
    // 3. KIEM TRA CSRF TOKEN
    // =========================================

    private boolean validToken(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        String expected =
                (String) session.getAttribute("reviewCsrfToken");

        String actual = request.getParameter("csrfToken");

        return expected != null && expected.equals(actual);
    }

    // =========================================
    // 4. LOC TRANG THAI REVIEW
    // =========================================

    private String reviewFilter(String raw) {

        if (raw == null) {
            return "all";
        }

        String value = raw.trim().toLowerCase(Locale.ROOT);

        if ("visible".equals(value)) {
            return "visible";
        }

        if ("hidden".equals(value)) {
            return "hidden";
        }

        return "all";
    }

    // =========================================
    // 5. LOC TRANG THAI REPORT
    // =========================================

    private String reportFilter(String raw) {

        if (raw == null) {
            return "all";
        }

        String value = raw.trim().toLowerCase(Locale.ROOT);

        if ("pending".equals(value)) {
            return "pending";
        }

        if ("resolved".equals(value)) {
            return "resolved";
        }

        if ("rejected".equals(value)) {
            return "rejected";
        }

        return "all";
    }

    // =========================================
    // 6. DO GET - XEM DANH SACH REVIEW
    // UC-23.1: VIEW REVIEWS FOR STAFF
    // =========================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        // 1. Kiem tra dang nhap Staff hoac Admin
        Employee user = getStaff(request, response);

        if (user == null) {
            return;
        }

        // 2. Tao token cho thao tac An/Hien
        ensureToken(request.getSession());

        // 3. Lay bo loc tu URL
        String reviewStatus = reviewFilter(
                request.getParameter("reviewStatus")
        );

        String reportStatus = reportFilter(
                request.getParameter("reportStatus")
        );

        try {

            // 4. Lay tat ca Review tu Database
            StaffReviewDAO dao = new StaffReviewDAO();

            List<Map<String, Object>> allReviews =
                    dao.getAllReviewsForStaff();

            // Danh sach sau khi loc
            List<Map<String, Object>> reviews = new ArrayList<>();

            int visibleCount = 0;
            int hiddenCount = 0;

            // 5. Duyet danh sach Review
            for (Map<String, Object> review : allReviews) {

                boolean hidden = Boolean.TRUE.equals(
                        review.get("isHidden")
                );

                // Dem Review an va hien
                if (hidden) {
                    hiddenCount++;
                } else {
                    visibleCount++;
                }

                // Hien tat ca
                if ("all".equals(reviewStatus)) {

                    reviews.add(review);

                // Chi hien Review da an
                } else if ("hidden".equals(reviewStatus) && hidden) {

                    reviews.add(review);

                // Chi hien Review dang cong khai
                } else if ("visible".equals(reviewStatus) && !hidden) {

                    reviews.add(review);
                }
            }

            // 6. Gui du lieu Review sang JSP
            request.setAttribute("reviews", reviews);

            request.setAttribute(
                    "allReviewCount",
                    allReviews.size()
            );

            request.setAttribute(
                    "visibleReviewCount",
                    visibleCount
            );

            request.setAttribute(
                    "hiddenReviewCount",
                    hiddenCount
            );

            request.setAttribute(
                    "reviewStatusFilter",
                    reviewStatus
            );

            // 7. Du lieu Report
            // Hien tai chua xu ly Review Report
            request.setAttribute("reviewReportsEnabled", false);

            request.setAttribute(
                    "reports",
                    new ArrayList<Map<String, Object>>()
            );

            request.setAttribute("allReportCount", 0);
            request.setAttribute("pendingReportCount", 0);
            request.setAttribute("resolvedReportCount", 0);
            request.setAttribute("rejectedReportCount", 0);

            request.setAttribute(
                    "reportStatusFilter",
                    reportStatus
            );

            // 8. Mo trang quan ly Review
            request.getRequestDispatcher(
                    "/WEB-INF/review/staff-list.jsp"
            ).forward(request, response);

        } catch (SQLException e) {

            throw new ServletException(
                    "Không thể tải danh sách đánh giá.",
                    e
            );
        }
    }

    // =========================================
    // 7. DO POST - AN / HIEN REVIEW
    // UC-23.2: HIDE / SHOW REVIEWS
    // =========================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        // 1. Kiem tra dang nhap
        Employee user = getStaff(request, response);

        if (user == null) {
            return;
        }

        // 2. Chi Admin moi duoc An/Hien
        if (!user.isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin mới được phép kiểm duyệt đánh giá."
            );

            return;
        }

        // 3. Kiem tra CSRF Token
        if (!validToken(request)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Phiên làm việc không hợp lệ. Vui lòng tải lại trang."
            );

            return;
        }

        // 4. Lay action tu form
        String action = request.getParameter("action");

        boolean success = false;

        try {

            if ("visibility".equals(action)) {

                // 5. Lay ID Review
                int reviewId = Integer.parseInt(
                        request.getParameter("reviewId")
                );

                if (reviewId <= 0) {

                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "ID đánh giá không hợp lệ."
                    );

                    return;
                }

                // 6. Lay trang thai An/Hien
                String hiddenParam =
                        request.getParameter("hidden");

                if (!"true".equals(hiddenParam)
                        && !"false".equals(hiddenParam)) {

                    response.sendError(
                            HttpServletResponse.SC_BAD_REQUEST,
                            "Trạng thái đánh giá không hợp lệ."
                    );

                    return;
                }

                boolean hidden =
                        Boolean.parseBoolean(hiddenParam);

                // 7. Goi DAO cap nhat trang thai Review
                success = new StaffReviewDAO().setReviewHidden(
                        reviewId,
                        hidden,
                        user,
                        request.getRemoteAddr()
                );

            } else if ("resolveReport".equals(action)) {

                // Chuc nang xu ly Report chua duoc ho tro
                response.sendError(
                        HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "Chức năng xử lý báo cáo chưa được hỗ trợ."
                );

                return;

            } else {

                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Thao tác không hợp lệ."
                );

                return;
            }

            // 8. Thong bao ket qua
            HttpSession session = request.getSession();

            if (success) {

                session.setAttribute(
                        "successMessage",
                        "Thao tác kiểm duyệt thành công."
                );

            } else {

                session.setAttribute(
                        "errorMessage",
                        "Không thể thực hiện thao tác. "
                        + "Đánh giá có thể đã thay đổi trạng thái."
                );
            }

            // 9. Quay ve danh sach Review
            String url = request.getContextPath()
                    + "/staff/reviews?reviewStatus="
                    + reviewFilter(
                            request.getParameter("reviewStatus")
                    )
                    + "&reportStatus="
                    + reportFilter(
                            request.getParameter("reportStatus")
                    );

            response.sendRedirect(url);

        } catch (NumberFormatException e) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "ID đánh giá không hợp lệ."
            );

        } catch (SQLException e) {

            throw new ServletException(
                    "Không thể cập nhật trạng thái đánh giá.",
                    e
            );
        }
    }
}