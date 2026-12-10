package controller;

import dao.ProductDAO;
import model.Product;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Collections;

@WebServlet(name = "HomeServlet", urlPatterns = {"/home", ""})
public class HomeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        ProductDAO productDao = new ProductDAO();

        List<Product> productList
                = productDao.getActiveProducts();

        request.setAttribute("productList", productList);

        request.setAttribute(
                "bannerList",
                Collections.emptyList()
        );

        request.getRequestDispatcher("/WEB-INF/home.jsp")
                .forward(request, response);
    }
}