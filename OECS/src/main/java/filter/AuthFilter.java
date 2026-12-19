package filter;

import com.google.gson.JsonObject;
import dao.AccountDAO;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import model.Account;
import model.Employee;
import model.Customer;
import service.SessionRegistry;

@WebFilter(filterName = "AuthFilter", urlPatterns = {"/*"})

public class AuthFilter implements Filter {

    private static final List<String> PUBLIC_URLS = Arrays.asList(
            "",
            "/",
            "/home",
            "/shop",
            "/api/search",
            "/login",
            "/register",
            "/forgot-password",
            "/reset-password",
            "/logout",
            "/favicon.ico",
            "/payment/vnpay/ipn",
            "/payment/vnpay/return"
    );

    private static final List<String> PUBLIC_PREFIXES = Arrays.asList(
            "/assets/",
            "/css/",
            "/js/",
            "/images/",
            "/uploads/"
    );

    private static final List<String> AUTHENTICATED_URLS = Arrays.asList(
            "/profile"
    );

    private static final List<String> ORDER_CUSTOMER_URLS = Arrays.asList(
            "/checkout",
            "/my-orders",
            "/my-orders/detail",
            "/my-orders/cancel",
            "/order-success",
            "/payment",
            "/payment/action"
    );

    private static final List<String> CUSTOMER_URLS = Arrays.asList(
            "/cart",
            "/return-exchange",
            "/review",
            "/notification"
    );

    private static final List<String> STAFF_ADMIN_URLS = Arrays.asList(
            "/admin/orders",
            "/admin/orders/detail",
            "/brand",
            "/product",
            "/product-sku",
            "/staff/voucher",
            "/inventory",
            "/staff/return-exchange",
            "/staff/reviews",
            "/staff/dashboard",
            "/staff/refunds",
            "/staff/customers"
    );

    private static final List<String> ADMIN_URLS = Arrays.asList(
            "/category",
            "/sku-bulk",
            "/sku-images",
            "/user",
            "/admin/dashboard",
            "/admin/report",
            "/admin/report/export",
            "/admin/audit-log",
            "/admin/stock-requests"
    );

    @Override
    public void init(FilterConfig filterConfig)
            throws ServletException {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
            FilterChain chain) throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;

        HttpServletResponse httpResponse = (HttpServletResponse) response;

        HttpSession session = httpRequest.getSession(false);

        String contextPath = httpRequest.getContextPath();

        // URL rewriting may append a session id on the first visit before cookies exist.
        // Authorization must use the same path as the servlet mapping.
        String relativePath = httpRequest.getRequestURI().substring(contextPath.length())
                .replaceAll("(?i);jsessionid=[^/;]*", "");
        if ("/admin/orders/".equals(relativePath)) {
            relativePath = "/admin/orders";
        }
        Object sessionUser = null;
        if (session != null) {
            try {
                sessionUser = session.getAttribute("loggedInUser");
            } catch (IllegalStateException e) {
                session = null;
            }
        }

        Account user = sessionUser instanceof Account ? (Account) sessionUser : null;

        if (user != null && !SessionRegistry.isCurrent(user.getAccountId(), session)) {
            try {
                session.invalidate();
            } catch (IllegalStateException e) {
                // Session đã bị hủy bởi request khác.
            }
            session = null;
            user = null;
        }

        boolean isLoginPage = "/login".equals(relativePath);
        boolean isRegisterPage = "/register".equals(relativePath);
        boolean isHomePage = "".equals(relativePath)
                || "/".equals(relativePath)
                || "/home".equals(relativePath);

        if (user instanceof Employee && ((Employee) user).isAdminOrStaff() && (isLoginPage || isRegisterPage || isHomePage)) {
            Employee employee = (Employee) user;

            if (employee.isAdmin()) {
                httpResponse.sendRedirect(contextPath + "/admin/dashboard");
            } else if (employee.isStaff()) {
                httpResponse.sendRedirect(contextPath + "/staff/dashboard");
            } else {
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
            }
            return;
        }

        if (user != null && (isLoginPage || isRegisterPage)) {
            httpResponse.sendRedirect(contextPath + "/home");
            return;
        }

        boolean isPublicUrl = PUBLIC_URLS.contains(relativePath);

        boolean isStaticResource = PUBLIC_PREFIXES.stream().anyMatch(relativePath::startsWith);

        boolean orderPage = ORDER_CUSTOMER_URLS.contains(relativePath);
        boolean jsonRequest = "/notification".equals(relativePath)
                || ("/checkout".equals(relativePath)
                && "application/json".equals(httpRequest.getHeader("Accept")));

        if (isPublicUrl || isStaticResource) {
            chain.doFilter(request, response);
        } else if (user == null) {
            if (jsonRequest) { // AJAX clients expect JSON instead of the login page.
                sendJsonError(httpResponse, HttpServletResponse.SC_UNAUTHORIZED, "Phiên đăng nhập đã hết hạn.");
                return;
            }
            httpResponse.sendRedirect(contextPath + "/login");
        } else {
            AccountDAO accountDAO = new AccountDAO();

            Account currentUser = accountDAO.getAccountById(user.getAccountId());

            if (currentUser == null || !currentUser.isActive()) {

                session.invalidate();
                if (jsonRequest) {
                    sendJsonError(httpResponse, HttpServletResponse.SC_UNAUTHORIZED, "Tài khoản đã bị khóa hoặc không còn hợp lệ.");
                    return;
                }

                httpRequest.getSession(true).setAttribute("errorMessage",
                        "Tài khoản của bạn đã bị khóa hoặc không còn hợp lệ.");

                httpResponse.sendRedirect(contextPath + "/login");

            } else {
                user = currentUser;

                session.setAttribute("loggedInUser", currentUser);

                if (AUTHENTICATED_URLS.contains(relativePath)) {
                    chain.doFilter(request, response);
                } else {

                    boolean isCustomerUrl = orderPage || CUSTOMER_URLS.contains(relativePath);

                    if (isCustomerUrl) {

                        if (!(user instanceof Customer) || (orderPage && !validOrderCustomer((Customer) user))) {
                            if (jsonRequest) {
                                String message = orderPage ? "Chỉ khách hàng được thanh toán."
                                        : "Bạn không có quyền xem thông báo này.";
                                sendJsonError(httpResponse, HttpServletResponse.SC_FORBIDDEN, message);
                                return;
                            }
                            session.setAttribute("toastMessage",
                                    "Bạn không có quyền truy cập chức năng dành cho khách hàng!");

                            session.setAttribute("toastType", "error");

                            httpResponse.sendRedirect(contextPath + "/home");
                        } else {
                            // BR-03: Pass the account reloaded from the database to the order controllers.
                            if (orderPage) {
                                httpRequest.setAttribute("authenticatedCustomer", user);
                            }
                            chain.doFilter(request, response);
                        }
                    } else {
                        boolean isAdminUrl = ADMIN_URLS.contains(relativePath);
                        boolean isStaffAdminUrl = STAFF_ADMIN_URLS.contains(relativePath);

                        if (!(user instanceof Employee)) {
                            session.setAttribute("toastMessage",
                                    "Bạn không có quyền truy cập chức năng này!");
                            session.setAttribute("toastType", "error");

                            httpResponse.sendRedirect(contextPath + "/home");
                        } else {

                            Employee employee = (Employee) user;

                            if (isAdminUrl || isStaffAdminUrl) {

                                String method = httpRequest.getMethod();
                                String view = httpRequest.getParameter("view");

                                boolean isGet = "GET".equals(method);
                                boolean isPost = "POST".equals(method);
                                boolean isAdmin = employee.isAdmin();
                                boolean isStaff = employee.isStaff();
                                boolean allowed = false;

                                if (isAdmin || (isStaff && !isAdminUrl)) {

                                    switch (relativePath) {
                                        case "/brand":
                                            allowed = isAdmin || (isGet && (view == null || "list".equals(view)));
                                            break;

                                        case "/product":
                                            allowed = isAdmin || (isGet && (view == null
                                                    || "list".equals(view) || "detail".equals(view)));
                                            break;

                                        case "/staff/voucher":
                                            allowed = isAdmin || (isGet && (view == null
                                                    || view.trim().isEmpty()
                                                    || "list".equals(view) || "usage".equals(view)));
                                            break;

                                        case "/product-sku":
                                        case "/inventory":
                                        case "/staff/reviews":
                                            allowed = isAdmin || isGet;
                                            break;

                                        case "/staff/dashboard":
                                            allowed = isStaff && isGet;
                                            break;

                                        case "/staff/refunds":
                                            allowed = isGet || isPost;
                                            break;
                                        case "/staff/return-exchange":
                                            allowed = isGet || ((isAdmin || isStaff) && isPost);
                                            break;

                                        case "/admin/orders":
                                            allowed = isGet || isPost;
                                            break;

                                        case "/admin/orders/detail":
                                            allowed = isGet;
                                            break;

                                        case "/staff/customers":
                                            allowed = isGet && (view == null
                                                    || "list".equals(view)
                                                    || "detail".equals(view));
                                            break;

                                        default:
                                            allowed = isAdmin;
                                            break;
                                    }
                                }

                                if (allowed) {
                                    chain.doFilter(request, response);
                                } else {
                                    session.setAttribute("toastMessage",
                                            "Bạn không có quyền thực hiện thao tác này!");
                                    session.setAttribute("toastType", "error");

                                    httpResponse.sendRedirect(contextPath + "/home");
                                }

                            } else {
                                session.setAttribute("toastMessage", "Đường dẫn không hợp lệ!");
                                session.setAttribute("toastType", "error");

                                httpResponse.sendRedirect(contextPath + "/home");
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean validOrderCustomer(Customer user) {
        return user.isCustomer() && user.getAccountId() > 0 && user.getCustomerId() > 0;
    }

    private void sendJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        JsonObject result = new JsonObject();
        result.addProperty("error", message);
        response.getWriter().write(result.toString());
    }

    @Override
    public void destroy() {
    }
}
