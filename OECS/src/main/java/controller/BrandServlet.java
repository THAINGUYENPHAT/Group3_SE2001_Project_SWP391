package controller;

import dao.BrandDAO;
import model.Brand;
import service.AuditLogService;
import model.Account;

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

    private final AuditLogService auditLogService
            = new AuditLogService();

    /** UC-17.1: Show the list or authorize access to a brand management form. */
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

    private void showBrandList(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        BrandDAO dao = new BrandDAO();

        final int pageSize = 10;

        String keyword = request.getParameter("keyword");
        keyword = keyword == null ? "" : keyword.trim();

        int page = 1;

        try {
            String pageText = request.getParameter("page");

            if (pageText != null) {
                page = Integer.parseInt(pageText);
            }

            if (page < 1) {
                page = 1;
            }
        } catch (NumberFormatException e) {
            page = 1;
        }

        int totalBrands;

        if (keyword.isEmpty()) {
            totalBrands = dao.countBrands();
        } else {
            totalBrands = dao.countSearchResults(keyword);
        }

        int totalPages = Math.max(
                1,
                (int) Math.ceil((double) totalBrands / pageSize)
        );

        if (page > totalPages) {
            page = totalPages;
        }

        List<Brand> brandList;

        if (keyword.isEmpty()) {
            brandList = dao.getListByPage(page, pageSize);
        } else {
            brandList = dao.searchByNameAndPage(
                    keyword, page, pageSize
            );
        }

        Map<Integer, Integer> productCounts
                = dao.getProductCounts(brandList);

        int startItem = totalBrands == 0
                ? 0
                : (page - 1) * pageSize + 1;

        int endItem = Math.min(page * pageSize, totalBrands);

        request.setAttribute("brandList", brandList);
        request.setAttribute("keyword", keyword);
        request.setAttribute("productCounts", productCounts);
        request.setAttribute("currentPage", page);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("totalBrands", totalBrands);
        request.setAttribute("tradingBrandCount", dao.countTradingBrands(keyword));
        request.setAttribute("startItem", startItem);
        request.setAttribute("endItem", endItem);

        request.getRequestDispatcher("/WEB-INF/brand/list.jsp")
                .forward(request, response);
    }

    private void showBrandForm(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        String list = request.getContextPath() + "/brand?view=list";
        int id = getBrandId(request);
        if (id <= 0) {
            response.sendRedirect(list + "&error=invalidId");
        } else if ("delete".equals(view)) {
            showDeleteConfirmation(request, response, id);
        } else {
            Brand brand = new BrandDAO().getById(id);
            if (brand == null) {
                response.sendRedirect(list + "&error=notFound");
            } else {
                request.setAttribute("brand", brand);
                request.getRequestDispatcher("/WEB-INF/brand/edit.jsp").forward(request, response);
            }
        }
    }

    private void showDeleteConfirmation(HttpServletRequest request, HttpServletResponse response,
            int id) throws IOException {
        try {
            BrandDAO dao = new BrandDAO();
            Brand brand = dao.getById(id);
            if (brand == null) {
                response.sendRedirect(request.getContextPath() + "/brand?view=list&error=notFound");
            } else {
                request.setAttribute("brand", brand);
                request.setAttribute("productCount", dao.countProductsByBrandId(id));
                request.getRequestDispatcher("/WEB-INF/brand/delete.jsp").forward(request, response);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cannot open Delete Brand page", e);
            response.sendRedirect(request.getContextPath() + "/brand?view=list&error=server");
        }
    }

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
            return Integer.parseInt(request.getParameter("id"));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /** UC-17.2 and UC-17.3: Validate both forms and exclude the edited brand from duplicate checks. */
    private void saveBrand(HttpServletRequest request, HttpServletResponse response, int id) throws IOException {
        BrandDAO dao = new BrandDAO();
        boolean create = id == 0;
        String base = request.getContextPath() + "/brand?view=";
        String form = base + (create ? "create" : "edit&id=" + id);
        String name = request.getParameter("name");
        String logoUrl = request.getParameter("logoUrl");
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
            } else if (logoUrl != null && (logoUrl.length() > 2048 || !logoUrl.matches("(?i)^https?://.+"))) {
                destination = form + "&error=logo";
            } else if (!create && dao.getById(id) == null) {
                destination = base + "list&error=notFound";
            } else if (dao.isNameExists(name, id)) {
                destination = form + "&error=duplicate";
            } else {
                Brand brand = new Brand(id, name, logoUrl);
                int result = create ? dao.insert(brand) : dao.edit(brand);
                if (result == 1) {
                    Account user = (Account) request.getSession().getAttribute("loggedInUser");
                    auditLogService.log(user, create ? "CREATE_BRAND" : "UPDATE_BRAND", "BRAND", null,
                            (create ? "Created brand: " : "Updated brand: ") + name, request);
                    destination = base + "list&success=" + (create ? "create" : "edit");
                } else {
                    destination = form + "&error=save";
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cannot save brand", e);
            destination = form + "&error=server";
        }
        response.sendRedirect(destination);
    }

    /** UC-17.4: Recheck product references before deactivating the brand. */
    private void deleteBrand(HttpServletRequest request, HttpServletResponse response, int id) throws IOException {
        BrandDAO dao = new BrandDAO();
        String base = request.getContextPath() + "/brand?view=";
        String form = base + "delete&id=" + id;
        String destination;
        try {
            Brand existing = dao.getById(id);
            if (existing == null) {
                destination = base + "list&error=notFound";
            } else if (dao.countProductsByBrandId(id) > 0) {
                destination = form + "&error=hasProducts";
            } else if (dao.delete(existing) == 1) {
                Account user = (Account) request.getSession().getAttribute("loggedInUser");
                auditLogService.log(user, "DELETE_BRAND", "BRAND", null,
                        "Deleted brand: " + existing.getBrandName(), request);
                destination = base + "list&success=delete";
            } else {
                destination = form + "&error=delete";
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Cannot delete brand", e);
            destination = form + "&error=server";
        }
        response.sendRedirect(destination);
    }

    private boolean isValidBrandName(String name) {
        return name != null
                && name.matches("^[\\p{L}\\p{M}\\p{N} ]+$");
    }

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
