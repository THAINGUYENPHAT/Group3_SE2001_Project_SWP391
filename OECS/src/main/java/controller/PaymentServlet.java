package controller;

import dao.OrderDAO;
import dao.PaymentDAO;

import model.Order;

import payment.PaymentGateway;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Customer;

@WebServlet(
        name = "PaymentServlet",
        urlPatterns = {
            "/payment",
            "/payment/action"
        }
)
public class PaymentServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(PaymentServlet.class.getName());

    private final PaymentDAO payments = new PaymentDAO();
    private final OrderDAO orders = new OrderDAO();

    private int getOrderId(HttpServletRequest request) {
        try {
            return Integer.parseInt(
                    request.getParameter("id")
            );
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** UC-10: Verify ownership and check for expiration before rendering. */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        if (!PaymentDAO.isPaymentEnabled()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Chức năng thanh toán đang được cập nhật.");
        } else if (!"/payment".equals(request.getServletPath())) {
            response.setHeader("Allow", "POST");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else {
            showPayment(request, response);
        }
    }

    /**
     * UC-10 AF02 (BR-03, BR-18) checks ownership, evaluates expiry and reloads the order before
     * deciding whether payment is still available.
     */
    private void showPayment(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Customer user = (Customer) request.getAttribute("authenticatedCustomer");
        int orderId = getOrderId(request);
        int accountId = user.getAccountId();
        try {
            Order order = orders.findByIdAndUser(orderId, accountId);
            if (order == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
            } else {
                payments.expireOrder(accountId, orderId);
                Order current = orders.findByIdAndUser(orderId, accountId);
                if (current == null) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                } else if (!"PENDING_PAYMENT".equals(current.getOrderStatus())) {
                    response.sendRedirect(request.getContextPath() + "/my-orders/detail?id=" + orderId);
                } else {
                    renderPayment(request, response, current);
                }
            }
        } catch (IllegalArgumentException e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Không tìm thấy đơn hàng.");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Không tải được trang thanh toán.", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Chưa tải được thanh toán. Vui lòng thử lại.");
        }
    }

    /**
     * UC-10 (BR-17) displays the stored amount and deadline and prepares a session token for
     * payment actions.
     */
    private void renderPayment(HttpServletRequest request, HttpServletResponse response, Order order)
            throws ServletException, IOException {
        HttpSession session = request.getSession();
        synchronized (session) {
            if (session.getAttribute("paymentCsrf") == null) {
                session.setAttribute("paymentCsrf", UUID.randomUUID().toString());
            }
        }
        request.setAttribute("order", order);
        request.setAttribute("payableAmount", PaymentGateway.roundVnd(order.getTotalAmount()));
        request.setAttribute("paymentAvailable", PaymentGateway.available(order.getPaymentMethod()));
        request.getRequestDispatcher("/WEB-INF/checkout/payment.jsp").forward(request, response);
    }

    /** UC-10: Validate the action before starting VNPay, switching to COD or cancelling. */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        if (!PaymentDAO.isPaymentEnabled()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Chức năng thanh toán đang được cập nhật.");
        } else if (!"/payment/action".equals(request.getServletPath())) {
            response.setHeader("Allow", "GET");
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        } else {
            HttpSession session = request.getSession();
            String token = request.getParameter("csrfToken");
            int orderId = getOrderId(request);
            String action = request.getParameter("action");
            if (token == null || !token.equals(session.getAttribute("paymentCsrf"))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Yêu cầu không hợp lệ. Vui lòng tải lại trang.");
            } else if (orderId <= 0) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Mã đơn hàng không hợp lệ.");
            } else if (!"pay".equals(action) && !"cod".equals(action) && !"cancel".equals(action)) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Thao tác không hợp lệ.");
            } else {
                processPaymentAction(request, response, orderId, action);
            }
        }
    }

    /**
     * UC-10 AF06, AF07 and AF08 (BR-17) retry payment, switch to COD or cancel the same order
     * without extending its payment deadline.
     */
    private void processPaymentAction(HttpServletRequest request, HttpServletResponse response,
            int orderId, String action) {
        Customer user = (Customer) request.getAttribute("authenticatedCustomer");
        String destination = request.getContextPath() + "/payment?id=" + orderId;
        try {
            if ("pay".equals(action)) {
                destination = payments.getOrCreatePaymentUrl(user.getAccountId(), orderId, request.getRemoteAddr());
            } else {
                payments.changeOrCancel(user.getAccountId(), orderId, "cod".equals(action));
                destination = request.getContextPath() + "/my-orders/detail?id=" + orderId;
            }
        } catch (IllegalArgumentException e) {
            request.getSession().setAttribute("paymentError", e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Không khởi tạo được thanh toán.", e);
            request.getSession().setAttribute("paymentError", "Chưa mở được cổng thanh toán. "
                    + "Đơn vẫn chờ thanh toán đến hạn; thử lại sau 30 giây hoặc đổi COD.");
        }
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", destination);
    }
}
