package controller;

import dao.InventoryDAO;
import dao.InventoryListDAO;
import dao.SkuConditionDAO;

import model.Employee;
import model.InventoryMovement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

import java.net.URLEncoder;

import java.nio.charset.StandardCharsets;

import java.security.MessageDigest;

import java.sql.SQLException;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@WebServlet(
        name = "InventoryServlet",
        urlPatterns = {"/inventory"}
)
public class InventoryServlet extends HttpServlet {

    private static final int PAGE_SIZE = 25;

    private static final String JSP
            = "/WEB-INF/inventory/list.jsp";

    private static final Map<String, String> ACTION_LABELS
            = Map.of(
                    "IN", "Nhập kho",
                    "OUT", "Xuất kho",
                    "SET", "Kiểm kê",
                    "MARK_DEFECTIVE", "Chuyển sang hàng lỗi",
                    "RESTORE_DEFECTIVE", "Khôi phục hàng lỗi",
                    "SUPPLIER_RETURN", "Trả hàng cho nhà cung cấp"
            );

    // =====================================================
    // 1. VIEW INVENTORY
    // =====================================================
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException, ServletException {

        request.setCharacterEncoding("UTF-8");

        Employee user = authorize(request, response);

        if (user == null) {
            return;
        }

        int page = getPage(request);

        String keyword = getKeyword(request);

        String status = getStatus(request);

        String screen = param(request, "screen");

        request.setAttribute("keyword", keyword);
        request.setAttribute("status", status);

        request.setAttribute(
                "canAdjustStock",
                user.isAdmin()
        );

        // -------------------------------------------------
        // CREATE CSRF TOKEN FOR ADMIN
        // -------------------------------------------------
        if (user.isAdmin()) {

            HttpSession session = request.getSession();

            synchronized (session) {

                String token = (String) session.getAttribute(
                        "inventoryCsrfToken"
                );

                if (token == null || token.isBlank()) {

                    token = UUID.randomUUID().toString();

                    session.setAttribute(
                            "inventoryCsrfToken",
                            token
                    );
                }

                request.setAttribute("csrfToken", token);
            }
        }

        try {

            // =============================================
            // UC-22.2: VIEW STOCK HISTORY
            // =============================================
            if ("history".equals(screen)) {

                InventoryDAO dao = new InventoryDAO();

                if (request.getParameter("historyVariantId") == null) {

                    request.setAttribute(
                            "movements",
                            dao.getRecentMovements(40)
                    );

                } else {

                    int variantId = number(
                            request,
                            "historyVariantId",
                            1,
                            -1
                    );

                    String productName = variantId > 0
                            ? dao.getHistoryProductName(variantId)
                            : null;

                    if (productName == null) {

                        request.setAttribute(
                                "historyUnavailable",
                                true
                        );

                    } else {

                        int historyPage = number(
                                request,
                                "historyPage",
                                1,
                                1
                        );

                        List<InventoryMovement> rows
                                = dao.getVariantMovements(
                                        variantId,
                                        historyPage,
                                        PAGE_SIZE
                                );

                        request.setAttribute(
                                "historyVariantId",
                                variantId
                        );

                        request.setAttribute(
                                "historyProduct",
                                productName
                        );

                        request.setAttribute(
                                "historyPage",
                                historyPage
                        );

                        request.setAttribute(
                                "moreHistory",
                                rows.size() > PAGE_SIZE
                        );

                        request.setAttribute(
                                "movements",
                                rows.subList(
                                        0,
                                        Math.min(PAGE_SIZE, rows.size())
                                )
                        );
                    }
                }

                // =============================================
                // UC-22.3: VIEW STOCK ADJUSTMENT FORM
                // =============================================
            } else if ("adjust".equals(screen)) {

                if (!user.isAdmin()) {

                    response.sendError(
                            HttpServletResponse.SC_FORBIDDEN,
                            "Chỉ Admin được phép điều chỉnh tồn kho."
                    );

                    return;
                }

                int variantId = number(
                        request,
                        "itemId",
                        1,
                        -1
                );

                InventoryListDAO.Page data
                        = new InventoryListDAO().load(
                                "",
                                "ALL",
                                1,
                                1,
                                variantId
                        );

                List<model.InventoryItem> items = data.groups.values()
                        .stream()
                        .findFirst()
                        .orElse(List.of());

                request.setAttribute("items", items);

                // ---------------------------------------------
                // LOAD ELIGIBLE PHYSICAL SKU CODES
                // ---------------------------------------------
                if (!items.isEmpty()
                        && items.get(0).isEditable()
                        && items.get(0).getVariantId() == variantId) {

                    try {

                        request.setAttribute(
                                "skuChoices",
                                SkuConditionDAO.listEligible(variantId)
                        );

                    } catch (SQLException ex) {

                        log(
                                "Không thể tải SKU cho phiên bản #"
                                + variantId,
                                ex
                        );

                        request.setAttribute(
                                "skuLoadFailed",
                                true
                        );
                    }
                }

                request.setAttribute(
                        "attrs",
                        data.attrs
                );

                // =============================================
                // UC-22.1: VIEW STOCK BY PRODUCT
                // =============================================
            } else {

                InventoryListDAO dao = new InventoryListDAO();

                InventoryListDAO.Page data = dao.load(
                        keyword,
                        status,
                        page,
                        PAGE_SIZE,
                        0
                );

                if (page > 1 && data.groups.isEmpty()) {

                    page = 1;

                    data = dao.load(
                            keyword,
                            status,
                            page,
                            PAGE_SIZE,
                            0
                    );
                }

                request.setAttribute(
                        "warehouse",
                        dao.getWarehouseSummary()
                );
                request.setAttribute(
                        "groups",
                        data.groups
                );

                request.setAttribute(
                        "images",
                        data.images
                );

                request.setAttribute(
                        "attrs",
                        data.attrs
                );

                request.setAttribute(
                        "autoOpen",
                        data.exact
                        || (data.total == 1 && !keyword.isEmpty())
                );

                request.setAttribute(
                        "totalItems",
                        data.total
                );

                request.setAttribute(
                        "totalPages",
                        Math.max(
                                1,
                                (data.total + PAGE_SIZE - 1) / PAGE_SIZE
                        )
                );
            }

        } catch (SQLException ex) {

            log("Không thể tải dữ liệu kho.", ex);

            request.setAttribute("loadFailed", true);
        }

        request.setAttribute("pageNumber", page);

        request.getRequestDispatcher(JSP)
                .forward(request, response);
    }

    // =====================================================
    // 2. UPDATE STOCK QUANTITY
    // =====================================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException, ServletException {

        request.setCharacterEncoding("UTF-8");

        Employee user = authorize(request, response);

        if (user == null) {
            return;
        }

        if (!user.isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin được phép cập nhật tồn kho."
            );

            return;
        }

        HttpSession session = request.getSession();

        String token = (String) session.getAttribute(
                "inventoryCsrfToken"
        );

        String actualToken = param(request, "csrfToken");

        // -------------------------------------------------
        // VALIDATE CSRF TOKEN
        // -------------------------------------------------
        if (token == null
                || token.isBlank()
                || !MessageDigest.isEqual(
                        token.getBytes(StandardCharsets.UTF_8),
                        actualToken.getBytes(StandardCharsets.UTF_8)
                )) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "CSRF token không hợp lệ."
            );

            return;
        }

        String action = param(request, "action");

        String version = request.getParameter("stockVersion");

        String note = param(request, "note");

        int variantId = number(
                request,
                "variantId",
                1,
                -1
        );

        int quantity = number(
                request,
                "quantity",
                0,
                -1
        );

        session.removeAttribute("inventorySuccess");
        session.removeAttribute("inventoryError");

        try {

            // ---------------------------------------------
            // VALIDATE ACTION
            // ---------------------------------------------
            if (!ACTION_LABELS.containsKey(action)) {

                throw new IllegalArgumentException(
                        "Thao tác điều chỉnh kho không hợp lệ."
                );
            }

            // ---------------------------------------------
            // VALIDATE QUANTITY
            // ---------------------------------------------
            if (variantId <= 0
                    || quantity < 0
                    || (quantity == 0 && !"SET".equals(action))) {

                throw new IllegalArgumentException(
                        "Phiên bản hoặc số lượng không hợp lệ."
                );
            }

            // ---------------------------------------------
            // VALIDATE STOCK VERSION
            // ---------------------------------------------
            if (version == null || version.isBlank()) {

                throw new IllegalArgumentException(
                        "Thiếu phiên bản tồn kho. Vui lòng tải lại trang."
                );
            }

            // ---------------------------------------------
            // GET SELECTED PHYSICAL SKU CODES
            // ---------------------------------------------
            String[] selectedCodes
                    = request.getParameterValues("skuCodes");

            // ---------------------------------------------
            // UPDATE INVENTORY
            // ---------------------------------------------
            int newStock = new InventoryDAO().changeStock(
                    variantId,
                    action,
                    quantity,
                    note,
                    user.getEmployeeId(),
                    user.getAccountId(),
                    version,
                    request.getRemoteAddr(),
                    selectedCodes == null
                            ? null
                            : String.join("\n", selectedCodes)
            );

            session.setAttribute(
                    "inventorySuccess",
                    ACTION_LABELS.get(action)
                    + " thành công. Tồn thực tế hiện tại là "
                    + newStock
                    + "."
            );

        } catch (IllegalArgumentException
                | IllegalStateException ex) {

            session.setAttribute(
                    "inventoryError",
                    ex.getMessage()
            );

        } catch (SQLException ex) {

            log("Không thể cập nhật tồn kho.", ex);

            session.setAttribute(
                    "inventoryError",
                    "Không thể cập nhật tồn kho. Vui lòng thử lại."
            );
        }

        // -------------------------------------------------
        // REDIRECT TO INVENTORY LIST
        // -------------------------------------------------
        String target = request.getContextPath()
                + "/inventory?keyword="
                + URLEncoder.encode(
                        getKeyword(request),
                        StandardCharsets.UTF_8
                )
                + "&status=" + getStatus(request)
                + "&page=" + getPage(request)
                + "&focus=" + variantId;

        response.sendRedirect(target);
    }

    // =====================================================
    // 3. AUTHORIZATION
    // =====================================================
    private Employee authorize(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException, ServletException {

        HttpSession session = request.getSession(false);

        if (session == null
                || !(session.getAttribute("loggedInUser") instanceof Employee)) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        Employee user = (Employee) session.getAttribute(
                "loggedInUser"
        );

        try {

            if (user.isActive()
                    && user.isAdminOrStaff()
                    && user.getEmployeeId() > 0
                    && new InventoryDAO()
                            .isAuthorizedStaff(user.getAccountId())) {

                return user;
            }

        } catch (SQLException ex) {

            throw new ServletException(
                    "Không thể kiểm tra quyền truy cập kho.",
                    ex
            );
        }

        response.sendError(
                HttpServletResponse.SC_FORBIDDEN,
                "Bạn không có quyền quản lý kho."
        );

        return null;
    }

    // =====================================================
    // 4. INPUT HELPERS
    // =====================================================
    private String param(
            HttpServletRequest request,
            String name) {

        return Objects.toString(
                request.getParameter(name),
                ""
        ).trim();
    }

    private int number(
            HttpServletRequest request,
            String name,
            int minimum,
            int fallback) {

        try {

            int value = Integer.parseInt(
                    param(request, name)
            );

            return value >= minimum
                    ? value
                    : fallback;

        } catch (NumberFormatException ex) {

            return fallback;
        }
    }

    private String getKeyword(
            HttpServletRequest request) {

        String keyword = param(request, "keyword");

        return keyword.substring(
                0,
                Math.min(100, keyword.length())
        );
    }

    private String getStatus(
            HttpServletRequest request) {

        String status = param(request, "status");

        return Set.of(
                "LOW",
                "OUT",
                "DEFECTIVE"
        ).contains(status)
                ? status
                : "ALL";
    }

    private int getPage(
            HttpServletRequest request) {

        return Math.min(
                100000,
                number(request, "page", 1, 1)
        );
    }
}
