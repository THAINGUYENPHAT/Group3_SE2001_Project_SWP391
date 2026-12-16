package controller;

import dao.InventoryDAO;
import model.Employee;
import model.InventoryMovement;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import java.sql.SQLException;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(
        name = "InventoryServlet",
        urlPatterns = {"/inventory"}
)
public class InventoryServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(
                    InventoryServlet.class.getName()
            );

    private static final int PAGE_SIZE = 25;

    private static final String JSP
            = "/WEB-INF/inventory/list.jsp";

    // =========================================
    // 1. VIEW INVENTORY
    // =========================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        Employee user = authorize(request, response);

        if (user != null) {
            String keyword
                    = trim(request.getParameter("keyword"));

            if (keyword.length() > 100) {

                keyword = keyword.substring(0, 100);
            }

            String status = normalizeStatus(
                    request.getParameter("status")
            );

            int page = positiveInt(
                    request.getParameter("page"),
                    1
            );

            page = Math.min(page, 100000);

            InventoryDAO dao = new InventoryDAO();

            try {

                int total = dao.countItems(
                        keyword,
                        status
                );

                int pages = (int) Math.max(
                        1L,
                        ((long) total + PAGE_SIZE - 1)
                        / PAGE_SIZE
                );

                page = Math.min(page, pages);

                request.setAttribute(
                        "items",
                        dao.findItems(
                                keyword,
                                status,
                                page,
                                PAGE_SIZE
                        )
                );

                String history = request.getParameter("historyVariantId");
                try {
                    if (history == null) {
                        request.setAttribute("movements", dao.getRecentMovements(40));
                    } else {
                        int variantId = positiveInt(history, -1);
                        String name = variantId > 0 ? dao.getHistoryProductName(variantId) : null;
                        if (name == null) {
                            request.setAttribute("historyUnavailable", true);
                        } else {
                            int historyPage = positiveInt(request.getParameter("historyPage"), 1);
                            request.setAttribute("historyVariantId", variantId);
                            request.setAttribute("historyProduct", name);
                            request.setAttribute("historyPage", historyPage);
                            List<InventoryMovement> rows = dao.getVariantMovements(variantId, historyPage, PAGE_SIZE);
                            request.setAttribute("moreHistory", rows.size() > PAGE_SIZE);
                            request.setAttribute("movements", rows.subList(0, Math.min(PAGE_SIZE, rows.size())));
                        }
                    }
                } catch (SQLException ex) {
                    LOGGER.log(Level.SEVERE, "Cannot load stock history", ex);
                    request.setAttribute("historyFailed", true);
                }

                request.setAttribute(
                        "keyword",
                        keyword
                );

                request.setAttribute(
                        "status",
                        status
                );

                request.setAttribute(
                        "pageNumber",
                        page
                );

                request.setAttribute(
                        "totalPages",
                        pages
                );

                request.setAttribute(
                        "totalItems",
                        total
                );

                request.setAttribute("canAdjustStock", user.isAdmin());
                if (user.isAdmin()) {
                    request.setAttribute("csrfToken", csrfToken(request.getSession()));
                }

                request.getRequestDispatcher(JSP)
                        .forward(request, response);

            } catch (SQLException ex) {

                LOGGER.log(
                        Level.SEVERE,
                        "Cannot load inventory",
                        ex
                );

                throw new ServletException(
                        "KhÃ´ng thá»ƒ táº£i dá»¯ liá»‡u tá»“n kho.",
                        ex
                );
            }
        }
    }

    // =========================================
    // 2. UPDATE INVENTORY
    // =========================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        Employee user = authorize(request, response);

        if (user != null) {
            // BR-33: Chá»‰ Admin Ä‘Æ°á»£c Ä‘iá»u chá»‰nh tá»“n kho thá»§ cÃ´ng.
            if (!user.isAdmin()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Chá»‰ Admin Ä‘Æ°á»£c phÃ©p cáº­p nháº­t tá»“n kho.");
            } else {
                HttpSession session
                        = request.getSession(false);

                String actual
                        = request.getParameter("csrfToken");

                String expected
                        = (String) session.getAttribute(
                                "inventoryCsrfToken"
                        );

                if (!constantTimeEquals(expected, actual)) {

                    response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "CSRF token khÃ´ng há»£p lá»‡."
                    );
                } else {
                    String action = trim(
                            request.getParameter("action")
                    );

                    String note = trim(
                            request.getParameter("note")
                    );

                    int variantId = positiveInt(
                            request.getParameter("variantId"),
                            -1
                    );

                    int quantity = nonnegativeInt(
                            request.getParameter("quantity")
                    );

                    try {

                        String actionLabel = actionLabel(action);
                        if (variantId <= 0 || quantity < 0 || (quantity == 0 && !"SET".equals(action))) {
                            throw new IllegalArgumentException("PhiÃªn báº£n hoáº·c sá»‘ lÆ°á»£ng khÃ´ng há»£p lá»‡.");
                        }
                        String version = request.getParameter("stockVersion");
                        if (version == null || version.isBlank()) {
                            throw new IllegalArgumentException("Thiáº¿u phiÃªn báº£n tá»“n kho. Vui lÃ²ng táº£i láº¡i trang.");
                        }

                        int newStock
                                = new InventoryDAO().changeStock(
                                        variantId,
                                        action,
                                        quantity,
                                        note,
                                        user.getEmployeeId(),
                                        user.getAccountId(),
                                        version,
                                        request.getRemoteAddr()
                                );

                        session.setAttribute(
                                "inventorySuccess",
                                actionLabel + " thÃ nh cÃ´ng. Tá»“n kho váº­t lÃ½ hiá»‡n táº¡i lÃ  " + newStock + "."
                        );

                        session.removeAttribute(
                                "inventoryError"
                        );

                    } catch (IllegalArgumentException
                            | IllegalStateException ex) {

                        session.setAttribute(
                                "inventoryError",
                                ex.getMessage()
                        );

                        session.removeAttribute(
                                "inventorySuccess"
                        );

                    } catch (SQLException ex) {

                        LOGGER.log(
                                Level.SEVERE,
                                "Stock update failed",
                                ex
                        );

                        session.setAttribute(
                                "inventoryError",
                                "KhÃ´ng thá»ƒ cáº­p nháº­t tá»“n kho. "
                                + "Vui lÃ²ng kiá»ƒm tra log vÃ  thá»­ láº¡i."
                        );

                        session.removeAttribute(
                                "inventorySuccess"
                        );
                    }

                    String keyword = trim(request.getParameter("keyword"));
                    if (keyword.length() > 100) {
                        keyword = keyword.substring(0, 100);
                    }
                    String target = request.getContextPath() + "/inventory?keyword="
                            + java.net.URLEncoder.encode(keyword, StandardCharsets.UTF_8)
                            + "&status=" + normalizeStatus(request.getParameter("status"))
                            + "&page=" + Math.min(100000, positiveInt(request.getParameter("page"), 1));
                    response.sendRedirect(target);
                }
            }
        }
    }

    // =========================================
    // 3. AUTHORIZATION
    // =========================================
    private Employee authorize(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException, ServletException {

        HttpSession session
                = request.getSession(false);

        Object logged = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(logged instanceof Employee)) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        Employee user = (Employee) logged;

        if (!user.isActive()
                || !user.isAdminOrStaff()
                || user.getEmployeeId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chá»‰ Staff/Admin cÃ³ thá»ƒ quáº£n lÃ½ tá»“n kho."
            );

            return null;
        }

        try {

            boolean authorized
                    = new InventoryDAO()
                            .isAuthorizedStaff(
                                    user.getAccountId()
                            );

            if (!authorized) {

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Báº¡n khÃ´ng cÃ³ quyá»n quáº£n lÃ½ kho."
                );

                return null;
            }

        } catch (SQLException ex) {

            LOGGER.log(
                    Level.SEVERE,
                    "Cannot check inventory access",
                    ex
            );

            throw new ServletException(
                    "KhÃ´ng thá»ƒ kiá»ƒm tra quyá»n truy cáº­p kho.",
                    ex
            );
        }

        return user;
    }

    // =========================================
    // 4. CSRF TOKEN
    // =========================================
    private static String csrfToken(
            HttpSession session) {

        String token = (String) session.getAttribute(
                "inventoryCsrfToken"
        );

        if (token == null) {

            token = UUID.randomUUID().toString();

            session.setAttribute(
                    "inventoryCsrfToken",
                    token
            );
        }

        return token;
    }

    private static boolean constantTimeEquals(
            String first,
            String second) {

        if (first == null || second == null) {

            return false;
        }

        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8)
        );
    }

    // =========================================
    // 5. NORMALIZE STATUS
    // =========================================
    private static String actionLabel(String action) {
        if ("IN".equals(action)) {
            return "Nháº­p kho";
        } else if ("OUT".equals(action)) {
            return "Xuáº¥t kho";
        } else if ("SET".equals(action)) {
            return "Kiá»ƒm kÃª";
        } else if ("MARK_DEFECTIVE".equals(action)) {
            return "Chuyá»ƒn sang hÃ ng lá»—i";
        } else if ("RESTORE_DEFECTIVE".equals(action)) {
            return "KhÃ´i phá»¥c hÃ ng lá»—i";
        } else if ("SUPPLIER_RETURN".equals(action)) {
            return "Tráº£ hÃ ng cho nhÃ  cung cáº¥p";
        } else {
            throw new IllegalArgumentException("Thao tÃ¡c Ä‘iá»u chá»‰nh kho khÃ´ng há»£p lá»‡.");
        }
    }

    private static String normalizeStatus(
            String status) {

        return "LOW".equals(status)
                || "OUT".equals(status)
                || "DEFECTIVE".equals(status)
                ? status
                : "ALL";
    }

    // =========================================
    // 6. INPUT HELPERS
    // =========================================
    private static String trim(String value) {

        return value == null
                ? ""
                : value.trim();
    }

    private static int positiveInt(
            String value,
            int fallback) {

        try {

            int number = Integer.parseInt(trim(value));

            return number > 0
                    ? number
                    : fallback;

        } catch (NumberFormatException ex) {

            return fallback;
        }
    }

    private static int nonnegativeInt(String value) {

        try {

            return Integer.parseInt(trim(value));

        } catch (NumberFormatException ex) {

            return -1;
        }
    }
}
