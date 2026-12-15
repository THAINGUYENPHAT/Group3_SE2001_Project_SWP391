package controller;

import dao.OrderDAO;
import model.Order;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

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

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession(false);

        Object loggedInUser = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(loggedInUser instanceof Customer)) {
            response.sendRedirect(
                    request.getContextPath() + "/login"
            );
            return;
        }

        Customer user = (Customer) loggedInUser;
        if (!user.isActive()
                || !user.isCustomer()
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được truy cập đơn hàng."
            );

            return;
        }
        int orderId;

        try {
            orderId = Integer.parseInt(
                    request.getParameter("id")
            );

            if (orderId <= 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mã đơn hàng không hợp lệ."
            );
            return;
        }

        try {
            Order order = orderDAO.findByIdAndUser(
                    orderId,
                    user.getAccountId()
            );

            if (order == null) {
                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND,
                        "Không tìm thấy đơn hàng."
                );
                return;
            }

            // Lấy tên sản phẩm từ đơn hàng đã lưu, không lấy từ giỏ hàng.
            Map<Integer, String> productNames = new LinkedHashMap<>();
            long totalQuantity = 0;

            for (Map<String, Object> item : orderDAO.findItems(
                    orderId, user.getAccountId())) {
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

            request.setAttribute("order", order);

            request.getRequestDispatcher(
                    "/WEB-INF/checkout/order-success.jsp"
            ).forward(request, response);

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
}
