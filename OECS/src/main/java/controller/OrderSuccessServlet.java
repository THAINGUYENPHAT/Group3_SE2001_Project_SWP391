package controller;

import dao.OrderDAO;
import model.Order;
import service.OrderService;
import service.OrderStatusPolicy;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Customer;

@WebServlet(
        name = "OrderSuccessServlet",
        urlPatterns = {"/order-success"}
)
public class OrderSuccessServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(OrderSuccessServlet.class.getName());

    private final OrderDAO orderDAO = new OrderDAO();

    /** UC-08.1, BR-02: Load the signed-in customer's saved order and its preview. */
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = (Customer) request.getAttribute("authenticatedCustomer");

        int orderId;
        try {
            orderId = Integer.parseInt(request.getParameter("id"));
        } catch (NumberFormatException e) {
            orderId = -1;
        }

        try {
            if (orderId <= 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
            } else {
                Order order = orderDAO.findByIdAndUser(orderId, user.getAccountId());
                if (order == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
                } else {
                    showOrderSuccess(request, response, order, user.getAccountId());
                }
            }
        } catch (SQLException e) {
            LOGGER.log(
                    Level.SEVERE,
                    "Loi tai thong tin don hang!",
                    e
            );

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Chưa tải được thông tin đơn hàng. Vui lòng thử lại."
            );
        }
    }

    /**
     * UC-08.1 step 7 (BR-02) builds the confirmation and product preview from saved order lines
     * after checkout has removed the purchased cart items.
     */
    private void showOrderSuccess(HttpServletRequest request, HttpServletResponse response,
            Order order, int accountId) throws ServletException, IOException, SQLException {
        Map<Integer, String> productNames = new LinkedHashMap<>();
        long totalQuantity = 0;

        List<Map<String, Object>> items = orderDAO.findItems(order.getOrderId(), accountId);
        for (Map<String, Object> item : items) {
            int productId = ((Number) item.get("productId")).intValue();
            String name = (String) item.get("productName");
            productNames.putIfAbsent(productId,
                    name == null || name.trim().isEmpty()
                            ? "Sản phẩm" : name.trim());
            totalQuantity += ((Number) item.get("quantity")).longValue();
        }

        String productTitle = "";
        if (!productNames.isEmpty()) {
            productTitle = productNames.values().iterator().next();
            if (productNames.size() > 1) {
                productTitle += " và " + (productNames.size() - 1)
                        + " loại sản phẩm khác";
            }
        }

        request.setAttribute("productTitle", productTitle);
        request.setAttribute("totalQuantity", totalQuantity);

        String status = OrderStatusPolicy.statusKey(order.getOrderStatus());
        request.setAttribute("order", order);
        request.setAttribute("orderItems", items);
        request.setAttribute("orderStatus", status);
        request.setAttribute("orderStatusLabel", OrderService.statusLabel(status));

        request.getRequestDispatcher(
                "/WEB-INF/checkout/order-success.jsp"
        ).forward(request, response);
    }
}
