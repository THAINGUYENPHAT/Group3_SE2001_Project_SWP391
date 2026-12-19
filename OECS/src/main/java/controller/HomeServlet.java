package controller;

import dao.ProductDAO;
import dao.ProductSkuDAO;
import model.Product;
import model.ProductSku;
import service.VariantTitleFormatter;
import java.util.Map;
import java.util.LinkedHashMap;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

@WebServlet(name = "HomeServlet", urlPatterns = {"/home", ""})
public class HomeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        ProductDAO productDao = new ProductDAO();

        List<Product> productList
                = productDao.getFeaturedProducts();

        ProductSkuDAO productSkuDao = new ProductSkuDAO();
        Map<Integer, String> cardTitles = new LinkedHashMap<>();
        for (int i = 0; i < productList.size() && i < 8; i++) {
            Product product = productList.get(i);
            if (product.isVisibleInShop()) {
                try {
                    ProductSku featuredSku
                            = productSkuDao.getFeaturedSkuByProductId(
                                    product.getProductId());
                    if (featuredSku != null) {
                        cardTitles.put(product.getProductId(), VariantTitleFormatter.format(
                                product.getProductName(), featuredSku.getAttributeValues()));
                        product.setSkus(java.util.Collections.singletonList(
                                featuredSku));
                    }
                } catch (IllegalStateException ex) {
                    getServletContext().log(
                            "Không tải được SKU nổi bật cho sản phẩm "
                                    + product.getProductId(), ex);
                }
            }
        }

        request.setAttribute("homeTitles", cardTitles);
        request.setAttribute("productList", productList);

        request.getRequestDispatcher("/WEB-INF/home.jsp")
                .forward(request, response);
    }
}
