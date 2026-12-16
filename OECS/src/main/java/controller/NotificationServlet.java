package controller;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dao.NotificationDAO;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Customer;
import model.Notification;

@WebServlet(name = "NotificationServlet", urlPatterns = "/notification")
public class NotificationServlet extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(NotificationServlet.class.getName());
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        prepareResponse(response);
        Customer customer = authorizeCustomer(request, response);
        if (customer != null) {
            try {
                String action = request.getParameter("action");
                if ("count".equals(action)) {
                    JsonObject result = new JsonObject();
                    result.addProperty("count", notificationDAO.countUnread(customer.getAccountId()));
                    response.getWriter().write(result.toString());
                } else if ("list".equals(action)) {
                    JsonArray result = new JsonArray();
                    for (Notification notification : notificationDAO.findLatest(customer.getAccountId())) {
                        JsonObject item = new JsonObject();
                        item.addProperty("id", notification.getNotificationId());
                        item.addProperty("orderId", notification.getOrderId());
                        item.addProperty("title", notification.getTitle() == null ? "" : notification.getTitle());
                        item.addProperty("message", notification.getMessage() == null ? "" : notification.getMessage());
                        item.addProperty("read", notification.isRead());
                        item.addProperty("createdAt", notification.getFormattedCreatedAt());
                        result.add(item);
                    }
                    response.getWriter().write(result.toString());
                } else {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Thao tác thông báo không hợp lệ.");
                }
            } catch (RuntimeException ex) {
                LOGGER.log(Level.SEVERE, "Không thể tải thông báo.", ex);
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Không tải được thông báo. Vui lòng thử lại.");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        prepareResponse(response);
        Customer customer = authorizeCustomer(request, response);
        if (customer != null) {
            if (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ.");
            } else if (!"read".equals(request.getParameter("action"))) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Thao tác thông báo không hợp lệ.");
            } else {
                try {
                    int id = Integer.parseInt(request.getParameter("id"));
                    if (id <= 0) {
                        writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Mã thông báo không hợp lệ.");
                    } else {
                        boolean updated = notificationDAO.markAsRead(id, customer.getAccountId());
                        JsonObject result = new JsonObject();
                        result.addProperty("success", updated);
                        if (!updated) {
                            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                            result.addProperty("error", "Không tìm thấy thông báo của bạn.");
                        }
                        response.getWriter().write(result.toString());
                    }
                } catch (NumberFormatException ex) {
                    writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Mã thông báo không hợp lệ.");
                } catch (RuntimeException ex) {
                    LOGGER.log(Level.SEVERE, "Không thể cập nhật thông báo.", ex);
                    writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Chưa đánh dấu được thông báo đã đọc. Vui lòng thử lại.");
                }
            }
        }
    }

    private Customer authorizeCustomer(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedInUser");
        Customer authorized = null;
        if (value == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Phiên đăng nhập đã hết hạn.");
        } else if (!(value instanceof Customer)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền xem thông báo này.");
        } else {
            Customer customer = (Customer) value;
            if (!customer.isActive() || customer.getCustomerId() <= 0 || customer.getAccountId() <= 0) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Tài khoản không hợp lệ.");
            } else {
                authorized = customer;
            }
        }
        return authorized;
    }

    private void prepareResponse(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        JsonObject result = new JsonObject();
        result.addProperty("error", message);
        response.getWriter().write(result.toString());
    }
}
