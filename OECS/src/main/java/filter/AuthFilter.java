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
            "/guide",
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

    private static final List<String> CUSTOMER_URLS = Arrays.asList(
            "/cart",
            "/checkout",
            "/my-orders",
            "/my-orders/detail",
            "/my-orders/cancel",
            "/order-success",
            "/payment",
            "/payment/action",
            "/return-exchange",
            "/review",
            "/review/report",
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
            "/staff/refunds"
    );

    private static final List<String> ADMIN_URLS = Arrays.asList(
            "/category",
            "/sku-bulk",
            "/sku-images",
            "/user",
            "/admin/dashboard",
            "/admin/report",
            "/admin/report/export",
            "/admin/audit-log"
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

        String relativePath = httpRequest.getRequestURI().substring(contextPath.length());

        Object sessionUser = session == null ? null : session.getAttribute("loggedInUser");
        Account user = sessionUser instanceof Account ? (Account) sessionUser : null;

        boolean isPublicUrl = PUBLIC_URLS.contains(relativePath);

        boolean isStaticResource = PUBLIC_PREFIXES.stream().anyMatch(relativePath::startsWith);

        if (isPublicUrl || isStaticResource) {
            chain.doFilter(request, response);
        } else if (user == null) {
            if ("/notification".equals(relativePath)) {
                notificationError(httpResponse, HttpServletResponse.SC_UNAUTHORIZED, "Phiên đăng nhập đã hết hạn.");
                return;
            }
            httpResponse.sendRedirect(contextPath + "/login");
        } else {
            AccountDAO accountDAO = new AccountDAO();

            Account currentUser = accountDAO.getAccountById(user.getAccountId());

            if (currentUser == null || !currentUser.isActive()) {

                session.invalidate();
                if ("/notification".equals(relativePath)) {
                    notificationError(httpResponse, HttpServletResponse.SC_UNAUTHORIZED, "Tài khoản đã bị khóa hoặc không còn hợp lệ.");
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

                    boolean isCustomerUrl = CUSTOMER_URLS.contains(relativePath);

                    if (isCustomerUrl) {

                        if (!(user instanceof Customer)) {
                            if ("/notification".equals(relativePath)) {
                                notificationError(httpResponse, HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền xem thông báo này.");
                                return;
                            }
                            session.setAttribute("toastMessage",
                                    "Bạn không có quyền truy cập chức năng dành cho khách hàng!");

                            session.setAttribute("toastType", "error");

                            httpResponse.sendRedirect(contextPath + "/home");
                        } else {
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

                                if ("/staff/dashboard".equals(relativePath) && !employee.isStaff()) {
                                    httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN);
                                    return;
                                }

                                if (employee.isAdmin()) {

                                    chain.doFilter(request, response);

                                } else if (isAdminUrl || !employee.isStaff()) {
                                    session.setAttribute("toastMessage",
                                            "Bạn không có quyền truy cập chức năng này!");

                                    session.setAttribute("toastType", "error");

                                    httpResponse.sendRedirect(contextPath + "/home");

                                } else {

                                    String method = httpRequest.getMethod();
                                    String view = httpRequest.getParameter("view");

                                    boolean isGet = "GET".equals(method);
                                    boolean isPost = "POST".equals(method);
                                    boolean allowed = false;

                                    switch (relativePath) {
                                        case "/brand":
                                            allowed = isGet && (view == null || "list".equals(view));
                                            break;

                                        case "/product":
                                            allowed = isGet && (view == null || "list".equals(view) || "detail".equals(view));
                                            break;

                                        case "/staff/voucher":
                                            allowed = isGet && (view == null || view.trim().isEmpty()
                                                    || "list".equals(view) || "usage".equals(view));
                                            break;

                                        case "/product-sku":
                                        case "/inventory":
                                        case "/staff/reviews":
                                        case "/staff/dashboard":
                                        case "/staff/refunds":
                                            allowed = isGet;
                                            break;

                                        case "/admin/orders":
                                        case "/staff/return-exchange":
                                            allowed = isGet || isPost;
                                            break;

                                        case "/admin/orders/detail":
                                            allowed = isGet;
                                            break;
                                    }

                                    if (allowed) {
                                        chain.doFilter(request, response);
                                    } else {
                                        session.setAttribute("toastMessage",
                                                "Bạn không có quyền thực hiện thao tác này!");
                                        session.setAttribute("toastType", "error");
                                        httpResponse.sendRedirect(contextPath + "/home");
                                    }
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

    private void notificationError(HttpServletResponse response, int status, String message) throws IOException {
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
