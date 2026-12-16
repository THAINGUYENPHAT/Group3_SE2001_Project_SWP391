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

@WebServlet(name = "StaffReviewServlet",
        urlPatterns = {"/staff/reviews"})
public class StaffReviewServlet extends HttpServlet {

    // 1. Kiểm tra quyền Staff hoặc Admin
    private Employee getStaff(HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null
                || !(session.getAttribute("loggedInUser") instanceof Employee)) {

            response.sendRedirect(request.getContextPath() + "/login");
            return null;
        }

        Employee user =
                (Employee) session.getAttribute("loggedInUser");

        if (!user.isActive()
                || !user.isAdminOrStaff()
                || user.getEmployeeId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Bạn không có quyền truy cập.");

            return null;
        }

        return user;
    }

    // 2. Tạo CSRF Token
    private String ensureToken(HttpSession session) {

        String token =
                (String) session.getAttribute("reviewCsrfToken");

        if (token == null) {
            token = UUID.randomUUID().toString();

            session.setAttribute("reviewCsrfToken", token);
        }

        return token;
    }

    // 3. Kiểm tra CSRF Token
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

    // 4. Lọc trạng thái Review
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

    // 5. Lọc trạng thái Report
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

    // 6. UC-23.1 - View Reviews for Staff
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Employee user = getStaff(request, response);

        if (user != null) {

            ensureToken(request.getSession());

            String reviewStatus =
                    reviewFilter(request.getParameter("reviewStatus"));

            String reportStatus =
                    reportFilter(request.getParameter("reportStatus"));

            try {
                StaffReviewDAO dao = new StaffReviewDAO();

                List<Map<String, Object>> allReviews =
                        dao.getAllReviewsForStaff();

                List<Map<String, Object>> reviews = new ArrayList<>();

                int visibleCount = 0;
                int hiddenCount = 0;

                // Lọc danh sách và đếm số lượng Review
                for (Map<String, Object> review : allReviews) {

                    boolean hidden =
                            Boolean.TRUE.equals(review.get("isHidden"));

                    if (hidden) {
                        hiddenCount++;
                    } else {
                        visibleCount++;
                    }

                    if ("all".equals(reviewStatus)) {
                        reviews.add(review);

                    } else if ("hidden".equals(reviewStatus) && hidden) {
                        reviews.add(review);

                    } else if ("visible".equals(reviewStatus) && !hidden) {
                        reviews.add(review);
                    }
                }

                request.setAttribute("reviews", reviews);
                request.setAttribute("allReviewCount", allReviews.size());
                request.setAttribute("visibleReviewCount", visibleCount);
                request.setAttribute("hiddenReviewCount", hiddenCount);
                request.setAttribute("reviewStatusFilter", reviewStatus);

                // Chức năng Report chưa được hỗ trợ
                request.setAttribute("reviewReportsEnabled", false);

                request.setAttribute("reports",
                        new ArrayList<Map<String, Object>>());

                request.setAttribute("allReportCount", 0);
                request.setAttribute("pendingReportCount", 0);
                request.setAttribute("resolvedReportCount", 0);
                request.setAttribute("rejectedReportCount", 0);
                request.setAttribute("reportStatusFilter", reportStatus);

                request.getRequestDispatcher(
                        "/WEB-INF/review/staff-list.jsp")
                        .forward(request, response);

            } catch (SQLException e) {
                throw new ServletException(
                        "Không thể tải danh sách đánh giá.", e);
            }
        }
    }

    // 7. UC-23.2 - Hide / Show Reviews
    @Override
    protected void doPost(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        Employee user = getStaff(request, response);

        if (user != null) {

            // Chỉ Admin được ẩn hoặc hiện Review
            if (!user.isAdmin()) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Chỉ Admin mới được phép kiểm duyệt đánh giá.");

            } else {

                if (!validToken(request)) {
                    response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "Phiên làm việc không hợp lệ. Vui lòng tải lại trang.");

                } else {
                    String action = request.getParameter("action");
                    boolean success = false;

                    try {

                        if ("visibility".equals(action)) {

                            int reviewId = Integer.parseInt(
                                    request.getParameter("reviewId"));

                            if (reviewId <= 0) {
                                response.sendError(
                                        HttpServletResponse.SC_BAD_REQUEST,
                                        "ID đánh giá không hợp lệ.");

                            } else {

                                String hiddenParam =
                                        request.getParameter("hidden");

                                if (!"true".equals(hiddenParam)
                                        && !"false".equals(hiddenParam)) {

                                    response.sendError(
                                            HttpServletResponse.SC_BAD_REQUEST,
                                            "Trạng thái đánh giá không hợp lệ.");

                                } else {
                                    boolean hidden =
                                            Boolean.parseBoolean(hiddenParam);

                                    success = new StaffReviewDAO()
                                            .setReviewHidden(
                                                    reviewId,
                                                    hidden,
                                                    user,
                                                    request.getRemoteAddr());

                                    HttpSession session =
                                            request.getSession();

                                    if (success) {
                                        session.setAttribute(
                                                "successMessage",
                                                "Thao tác kiểm duyệt thành công.");

                                    } else {
                                        session.setAttribute(
                                                "errorMessage",
                                                "Không thể thực hiện thao tác. "
                                                + "Đánh giá có thể đã thay đổi trạng thái.");
                                    }

                                    String url = request.getContextPath()
                                            + "/staff/reviews?reviewStatus="
                                            + reviewFilter(
                                                    request.getParameter("reviewStatus"))
                                            + "&reportStatus="
                                            + reportFilter(
                                                    request.getParameter("reportStatus"));

                                    response.sendRedirect(url);
                                }
                            }

                        } else if ("resolveReport".equals(action)) {

                            response.sendError(
                                    HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                                    "Chức năng xử lý báo cáo chưa được hỗ trợ.");

                        } else {

                            response.sendError(
                                    HttpServletResponse.SC_BAD_REQUEST,
                                    "Thao tác không hợp lệ.");
                        }

                    } catch (NumberFormatException e) {

                        response.sendError(
                                HttpServletResponse.SC_BAD_REQUEST,
                                "ID đánh giá không hợp lệ.");

                    } catch (SQLException e) {

                        throw new ServletException(
                                "Không thể cập nhật trạng thái đánh giá.", e);
                    }
                }
            }
        }
    }
}