package controller;

import dao.BrandDAO;
import model.Brand;
import service.ProductCatalogService;
import java.net.URI;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Employee;

@WebServlet(name = "BrandServlet", urlPatterns = {"/brand"})
public class BrandServlet extends HttpServlet {

    private static final Logger LOGGER
            = Logger.getLogger(BrandServlet.class.getName());


    /**
     * UC-17.1 (BR-01) allows Staff and Admin to browse brands. Only Admin may open a form
     * that changes a brand.
     */
    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        String view = request.getParameter("view");

        boolean form = "create".equals(view) || "edit".equals(view) || "delete".equals(view);
        if (view == null || "list".equals(view)) {
            showBrandList(request, response);
        } else if (!form) {
            response.sendRedirect(request.getContextPath() + "/brand?view=list");
        } else if (requireAdmin(request, response)) {
            if ("create".equals(view)) {
                request.getRequestDispatcher("/WEB-INF/brand/create.jsp").forward(request, response);
            } else {
                showBrandForm(request, response, view);
            }
        }
    }

    /**
     * UC-17.1: Lists up to ten brands per page with their product counts.
     * EX01: Keeps the search keyword and page available for a manual retry.
     */
    private void showBrandList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        final int pageSize = 10;
        String keyword = request.getParameter("keyword");
        keyword = keyword == null ? "" : keyword.trim();

        int savedId = keyword.isEmpty() ? getBrandId(request) : -1;
        int page = 1;
        String pageText = request.getParameter("page");
        if (pageText != null) {
            try {
                page = Math.max(1, Integer.parseInt(pageText));
            } catch (NumberFormatException e) {
                page = 1;
            }
        }

        try {
            BrandDAO dao = new BrandDAO();
            int totalBrands = keyword.isEmpty()
                    ? dao.countBrands()
                    : dao.countSearchResults(keyword);
            int totalPages = Math.max(1, (int) Math.ceil((double) totalBrands / pageSize));
            // UC-17.2 / UC-17.3: Show the saved row after the redirect.
            if (savedId > 0) {
                page = dao.countBrandsBefore(savedId) / pageSize + 1;
            }
            page = Math.min(page, totalPages);

            List<Brand> brandList = keyword.isEmpty()
                    ? dao.getListByPage(page, pageSize)
                    : dao.searchByNameAndPage(keyword, page, pageSize);
            Map<Integer, Integer> productCounts = dao.getProductCounts(brandList);

            int startItem = totalBrands == 0 ? 0 : (page - 1) * pageSize + 1;
            int endItem = Math.min(page * pageSize, totalBrands);

            request.setAttribute("brandList", brandList);
            request.setAttribute("productCounts", productCounts);
            request.setAttribute("totalPages", totalPages);
            request.setAttribute("totalBrands", totalBrands);
            request.setAttribute("tradingBrandCount", dao.countTradingBrands(keyword));
            request.setAttribute("startItem", startItem);
            request.setAttribute("endItem", endItem);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Cannot load brand list", e);
            request.setAttribute("loadError", true);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        request.setAttribute("keyword", keyword);
        request.setAttribute("currentPage", page);
        request.setAttribute("savedId", savedId);

        request.getRequestDispatcher("/WEB-INF/brand/list.jsp")
                .forward(request, response);
    }

    /**
     * UC-17.3 and UC-17.4 distinguish a missing brand from a failed database read. Both forms
     * show when linked products prevent deactivation.
     */
    private void showBrandForm(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        String list = request.getContextPath() + "/brand?view=list";
        int id = getBrandId(request);
        if (id <= 0) {
            response.sendRedirect(list + "&error=invalidId");
            return;
        }
        try {
            BrandDAO dao = new BrandDAO();
            Brand brand = dao.getById(id);
            boolean delete = "delete".equals(view);
            if (delete && brand != null && !brand.isActive()) {
                response.sendRedirect(list + "&error=changed");
                return;
            }
            if (brand == null) {
                response.sendRedirect(list + "&error=notFound");
                return;
            }
            request.setAttribute("brand", brand);
            if (brand.isActive()) {
                request.setAttribute("productCount", dao.countProductsByBrandId(id));
            }
            String page = delete ? "delete" : "edit";
            request.getRequestDispatcher("/WEB-INF/brand/" + page + ".jsp").forward(request, response);
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Cannot load brand", ex);
            response.sendRedirect(list + "&error=server");
        }
    }

    /**
     * UC-17.2, UC-17.3 and UC-17.4 (BR-01) require an active Admin before routing a create, edit
     * or delete request.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        if (requireAdmin(request, response)) {
            String action = request.getParameter("action");
            String list = request.getContextPath() + "/brand?view=list";
            if ("create".equals(action)) {
                saveBrand(request, response, 0);
            } else if ("edit".equals(action) || "delete".equals(action)) {
                int id = getBrandId(request);
                if (id <= 0) {
                    response.sendRedirect(list + "&error=invalidId");
                } else if ("edit".equals(action)) {
                    saveBrand(request, response, id);
                } else {
                    deleteBrand(request, response, id);
                }
            } else {
                response.sendRedirect(list);
            }
        }
    }

    private int getBrandId(HttpServletRequest request) {
        try {
            String id = request.getParameter("id");
            return id == null ? -1 : Integer.parseInt(id);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * UC-17.2 and UC-17.3 validate the name, logo and edit status. The service checks
     * uniqueness and records the change in one transaction.
     */
    private void saveBrand(HttpServletRequest request, HttpServletResponse response, int id) throws IOException {
        boolean create = id == 0;
        String base = request.getContextPath() + "/brand?view=";
        String form = base + (create ? "create" : "edit&id=" + id);
        String name = request.getParameter("name");
        String logoUrl = request.getParameter("logoUrl");
        String active = create ? "true" : request.getParameter("active");
        name = name == null ? "" : name.trim();
        logoUrl = logoUrl == null || logoUrl.trim().isEmpty() ? null : logoUrl.trim();

        String destination;
        try {
            if (name.isEmpty()) {
                destination = form + "&error=empty";
            } else if (name.length() > 100) {
                destination = form + "&error=length";
            } else if (!isValidBrandName(name)) {
                destination = form + "&error=special";
            } else if (!validLogoUrl(logoUrl)) {
                destination = form + "&error=logo";
            } else if (!"true".equals(active) && !"false".equals(active)) {
                destination = form + "&error=status";
            } else {
                Employee actor = (Employee) request.getSession().getAttribute("loggedInUser");
                Brand brand = new Brand(id, name, logoUrl, Boolean.parseBoolean(active));
                String result = new ProductCatalogService().saveBrand(
                        brand, false, actor, request.getRemoteAddr());
                if ("success".equals(result)) {
                    int savedId = brand.getBrandId();
                    destination = base + "list&success=" + (create ? "create" : "edit")
                            + "&id=" + savedId + "#brand-" + savedId;
                } else if ("notFound".equals(result)) {
                    destination = base + "list&error=notFound";
                } else {
                    destination = form + "&error=" + result;
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cannot save brand", e);
            destination = form + "&error=server";
        }
        response.sendRedirect(destination);
    }

    /**
     * UC-17.4 (FR-14) sends the name and logo shown at confirmation so the service can
     * reject stale deletion requests.
     */
    private void deleteBrand(HttpServletRequest request, HttpServletResponse response, int id) throws IOException {
        String list = request.getContextPath() + "/brand?view=list";
        String destination;
        try {
            Brand expected = new Brand(id, request.getParameter("expectedName"),
                    request.getParameter("expectedLogo"));
            Employee actor = (Employee) request.getSession().getAttribute("loggedInUser");
            String result = new ProductCatalogService().saveBrand(expected, true, actor, request.getRemoteAddr());
            destination = list + ("success".equals(result) ? "&success=delete" : "&error=" + result);
        } catch (SQLException | RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Cannot deactivate brand", ex);
            destination = list + "&error=server";
        }
        response.sendRedirect(destination);
    }

    /**
     * UC-17.2 and UC-17.3 allow a blank logo or an HTTP(S) URL with a valid host and at most
     * 2,048 characters.
     */
    private boolean validLogoUrl(String value) {
        if (value == null) {
            return true;
        }
        try {
            URI url = URI.create(value);
            return value.length() <= 2048 && url.getHost() != null && url.getUserInfo() == null
                    && url.getPort() <= 65535 && url.getPort() != 0
                    && ("http".equalsIgnoreCase(url.getScheme()) || "https".equalsIgnoreCase(url.getScheme()));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isValidBrandName(String name) {
        return name != null
                && name.matches("^[\\p{L}\\p{M}\\p{N} ]+$");
    }

    /**
     * BR-01 protects brand maintenance even when a user requests a form or submits a change
     * directly.
     */
    private boolean requireAdmin(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        jakarta.servlet.http.HttpSession session
                = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof Employee)
                || !((Employee) value).isActive()
                || !((Employee) value).isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin mới được phép thêm, sửa hoặc xóa thương hiệu."
            );

            return false;
        }

        return true;
    }
}
