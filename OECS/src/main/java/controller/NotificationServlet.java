package controller;

import dao.NotificationDAO;
import model.Notification;
import model.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

@WebServlet(
        name = "NotificationServlet",
        urlPatterns = "/notification"
)
public class NotificationServlet extends HttpServlet {

    private final NotificationDAO notificationDAO =
            new NotificationDAO();

    // 1. XEM THÔNG BÁO

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        prepareResponse(response);

        User user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        int accountId = user.getAccountId();
        String action = request.getParameter("action");

        try {

            if ("count".equals(action)) {

                int count = notificationDAO.countUnread(
                        accountId);

                response.getWriter().write(
                        "{\"count\":" + count + "}");

            } else if ("list".equals(action)) {

                List<Notification> list =
                        notificationDAO.findLatest(accountId);

                StringBuilder json = new StringBuilder("[");

                boolean first = true;

                for (Notification n : list) {

                    if (!first) {
                        json.append(",");
                    }

                    first = false;

                    json.append("{")
                        .append("\"id\":")
                        .append(n.getNotificationId())
                        .append(",\"orderId\":")
                        .append(n.getOrderId() == null
                                ? "null" : n.getOrderId())
                        .append(",\"title\":\"")
                        .append(escapeJson(n.getTitle()))
                        .append("\",\"message\":\"")
                        .append(escapeJson(n.getMessage()))
                        .append("\",\"read\":")
                        .append(n.isRead())
                        .append(",\"createdAt\":\"")
                        .append(escapeJson(
                                n.getFormattedCreatedAt()))
                        .append("\"}");
                }

                json.append("]");

                response.getWriter().write(json.toString());

            } else {

                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST);
            }

        } catch (RuntimeException ex) {

            throw new ServletException(
                    "Không thể tải thông báo.", ex);
        }
    }

    // 2. ĐÁNH DẤU ĐÃ ĐỌC

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        prepareResponse(response);

        User user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        // Yêu cầu AJAX từ website.
        // Không cho phép form bên ngoài gửi POST thông thường.

        if (!"XMLHttpRequest".equals(
                request.getHeader("X-Requested-With"))) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");

        if (!"read".equals(action)) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {

            int id = Integer.parseInt(
                    request.getParameter("id"));

            if (id <= 0) {
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            boolean updated = notificationDAO.markAsRead(
                    id, user.getAccountId());

            if (!updated) {

                response.setStatus(
                        HttpServletResponse.SC_NOT_FOUND);
            }

            response.getWriter().write(
                    "{\"success\":" + updated + "}");

        } catch (NumberFormatException ex) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST);

        } catch (RuntimeException ex) {

            throw new ServletException(
                    "Không thể cập nhật thông báo.", ex);
        }
    }

    // 3. KIỂM TRA CUSTOMER

    private User authorizeCustomer(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof User)) {

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED);

            return null;
        }

        User user = (User) value;

        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() == null
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN);

            return null;
        }

        return user;
    }

    // 4. RESPONSE JSON

    private void prepareResponse(
            HttpServletResponse response) {

        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    // 5. ESCAPE JSON

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char ch = value.charAt(i);

            switch (ch) {
                case '\\':
                    result.append("\\\\");
                    break;

                case '"':
                    result.append("\\\"");
                    break;

                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                default:
                    if (ch < 32) {
                        result.append(
                                String.format("\\u%04x", (int) ch));
                    } else {
                        result.append(ch);
                    }
                    break;
            }
        }

        return result.toString();
    }
}