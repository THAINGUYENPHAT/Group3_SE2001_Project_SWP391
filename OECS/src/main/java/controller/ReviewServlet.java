package controller;

import dao.ProductReviewDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

import model.ProductReview;
import model.Account;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import model.Customer;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet(name = "ReviewServlet", urlPatterns = {"/review"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 5L * 1024 * 1024,
        maxRequestSize = 17L * 1024 * 1024
)
public class ReviewServlet extends HttpServlet {

    private ProductReviewDAO reviewDAO;

    @Override
    public void init() throws ServletException {
        reviewDAO = new ProductReviewDAO();
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        ensureReviewToken(request.getSession());

        String view = request.getParameter("view");

        if (view == null || view.trim().isEmpty()) {
            view = "list";
        }

        switch (view) {
            case "list":
                showList(request, response, user);
                break;

            case "create":
                showCreate(request, response, user);
                break;

            case "edit":
                showEdit(request, response, user);
                break;

            case "delete":
                showDelete(request, response, user);
                break;

            default:
                redirectOrders(request, response);
                break;
        }
    }

    // =====================================================
    // 3. DO POST
    // =====================================================
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Customer user = authorizeCustomer(request, response);

        if (user == null) {
            return;
        }

        // Chỉ kiểm tra reviewCsrfToken.
        if (!validReviewToken(request)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Phiên làm việc không hợp lệ. "
                    + "Vui lòng tải lại trang."
            );

            return;
        }

        String action = request.getParameter("action");

        switch (action == null ? "" : action) {

            case "create":
                createReview(request, response, user);
                break;

            case "update":
                updateReview(request, response, user);
                break;

            case "delete":
                deleteReview(request, response, user);
                break;

            default:
                redirectOrders(request, response);
                break;
        }
    }

    // =====================================================
    // 4. AUTHORIZATION
    // =====================================================
    private Customer getLoggedInUser(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object value = session.getAttribute("loggedInUser");

        return value instanceof Customer
                ? (Customer) value
                : null;
    }

    private Customer authorizeCustomer(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        Customer user = getLoggedInUser(request);

        if (user == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return null;
        }

        if (!user.isActive()
                || user.getCustomerId() <= 0) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Customer được sử dụng chức năng đánh giá."
            );

            return null;
        }

        return user;
    }

    // =====================================================
    // 5. CSRF TOKEN
    // =====================================================
    private void ensureReviewToken(HttpSession session) {

        synchronized (session) {

            if (!(session.getAttribute(
                    "reviewCsrfToken") instanceof String)) {

                session.setAttribute(
                        "reviewCsrfToken",
                        UUID.randomUUID().toString()
                );
            }
        }
    }

    private boolean validReviewToken(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object expected
                = session.getAttribute("reviewCsrfToken");

        String actual
                = request.getParameter("csrfToken");

        return expected instanceof String
                && expected.equals(actual);
    }

    // =====================================================
    // 6. SHOW CREATE REVIEW
    // =====================================================
    private void showCreate(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws ServletException, IOException {

        try {

            int orderItemId = Integer.parseInt(
                    request.getParameter("orderItemId")
            );

            if (orderItemId <= 0) {

                setError(request, "Order Item không hợp lệ.");

                redirectOrders(request, response);
                return;
            }

            ProductReview existingReview
                    = reviewDAO.getReviewByOrderItemIdAndUserId(
                            orderItemId,
                            user.getAccountId()
                    );

            if (existingReview != null) {

                request.setAttribute(
                        "review",
                        existingReview
                );

                request.getRequestDispatcher(
                        "/WEB-INF/review/detail.jsp"
                ).forward(request, response);

                return;
            }

            int skuId = reviewDAO.getSkuIdByOrderItemId(
                    orderItemId
            );

            if (skuId <= 0) {

                setError(
                        request,
                        "Không tìm thấy sản phẩm."
                );

                redirectOrders(request, response);
                return;
            }

            boolean canReview = reviewDAO.canReview(
                    user.getAccountId(),
                    orderItemId,
                    skuId
            );

            if (!canReview) {

                setError(
                        request,
                        "Chỉ được đánh giá sản phẩm thuộc đơn COMPLETED "
                        + "trong 7 ngày kể từ khi giao hàng."
                );

                redirectOrders(request, response);
                return;
            }

            request.setAttribute("orderItemId", orderItemId);
            request.setAttribute("skuId", skuId);

            request.getRequestDispatcher(
                    "/WEB-INF/review/create.jsp"
            ).forward(request, response);

        } catch (NumberFormatException e) {

            setError(request, "Order Item không hợp lệ.");

            redirectOrders(request, response);
        }
    }

    // =====================================================
    // 7. CREATE REVIEW
    // =====================================================
    private void createReview(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException, ServletException {

        try {

            int orderItemId = Integer.parseInt(
                    request.getParameter("orderItemId")
            );

            int rating = Integer.parseInt(
                    request.getParameter("rating")
            );

            String comment
                    = request.getParameter("comment");

            if (orderItemId <= 0) {

                setError(request, "Order Item không hợp lệ.");

                redirectOrders(request, response);
                return;
            }

            if (rating < 1 || rating > 5) {

                setError(
                        request,
                        "Số sao phải từ 1 đến 5."
                );

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            if (comment != null
                    && comment.length() > 2000) {

                setError(
                        request,
                        "Nội dung đánh giá tối đa 2000 ký tự."
                );

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            if (containsSpam(comment)) {

                setError(
                        request,
                        "Nội dung đánh giá có dấu hiệu spam "
                        + "hoặc chứa liên kết quảng cáo."
                );

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            int skuId = reviewDAO.getSkuIdByOrderItemId(
                    orderItemId
            );

            if (skuId <= 0) {

                setError(
                        request,
                        "Không tìm thấy sản phẩm."
                );

                redirectOrders(request, response);
                return;
            }

            // Kiểm tra ảnh trước khi tạo đánh giá.
            List<Part> imageParts;

            try {

                imageParts = getImageParts(request);

                validateImageParts(imageParts, 0);

            } catch (IllegalArgumentException ex) {

                setError(request, ex.getMessage());

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            // userId trong ProductReview hiện đại diện
            // cho Account ID.
            ProductReview review = new ProductReview();

            review.setUserId(user.getAccountId());
            review.setOrderItemId(orderItemId);
            review.setSkuId(skuId);
            review.setRating(rating);
            review.setComment(comment);

            // DAO tiếp tục kiểm tra quyền sở hữu,
            // trùng đánh giá và giới hạn tần suất.
            int reviewId = reviewDAO.insertReview(review);

            if (reviewId == ProductReviewDAO.ALREADY_REVIEWED) {

                setError(
                        request,
                        "Sản phẩm trong đơn hàng này "
                        + "đã được đánh giá."
                );

                redirectOrders(request, response);
                return;
            }

            if (reviewId == ProductReviewDAO.RATE_LIMIT_REACHED) {

                setError(
                        request,
                        "Bạn đã gửi tối đa 10 đánh giá "
                        + "trong 10 phút. Vui lòng thử lại sau."
                );

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            if (reviewId == ProductReviewDAO.NOT_ELIGIBLE) {

                setError(
                        request,
                        "Đơn hàng chưa hoàn tất hoặc bạn "
                        + "không có quyền đánh giá sản phẩm này."
                );

                redirectOrders(request, response);
                return;
            }

            if (reviewId <= 0) {

                setError(
                        request,
                        "Không thể tạo đánh giá."
                );

                redirectCreate(
                        request, response, orderItemId
                );

                return;
            }

            String successMessage
                    = "Đánh giá sản phẩm thành công.";

            try {

                saveReviewImages(imageParts, reviewId);

            } catch (Exception uploadEx) {

                getServletContext().log(
                        "Đã lưu review " + reviewId
                        + " nhưng upload ảnh thất bại",
                        uploadEx
                );

                successMessage
                        = "Đánh giá đã được lưu nhưng "
                        + "một số ảnh có thể chưa được tải lên.";
            }

            request.getSession().removeAttribute(
                    "errorMessage"
            );

            setSuccess(request, successMessage);

            redirectCreate(
                    request, response, orderItemId
            );

        } catch (NumberFormatException e) {

            setError(
                    request,
                    "Dữ liệu đánh giá không hợp lệ."
            );

            redirectOrders(request, response);

        } catch (Exception e) {

            getServletContext().log(
                    "Lỗi tạo đánh giá", e
            );

            setError(
                    request,
                    "Có lỗi xảy ra khi tạo đánh giá."
            );

            redirectOrders(request, response);
        }
    }

    // =====================================================
    // 8. SHOW EDIT REVIEW
    // =====================================================
    private void showEdit(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws ServletException, IOException {

        try {

            int reviewId = Integer.parseInt(
                    request.getParameter("id")
            );

            ProductReview review
                    = reviewDAO.getReviewByIdAndUserId(
                            reviewId,
                            user.getAccountId()
                    );

            if (review == null) {

                try {
                    if (!reviewDAO.canEditReview(
                            reviewId, user.getAccountId())) {
                        
                        setError(request, "Đánh giá đã quá thời hạn sửa 7 ngày.");
                        
                        response.sendRedirect(
                                request.getContextPath() + "/review?view=list"
                        );
                        return;
                    }
                } catch (SQLException ex) {
                    Logger.getLogger(ReviewServlet.class.getName()).log(Level.SEVERE, null, ex);
                }

                setError(
                        request,
                        "Không tìm thấy đánh giá hoặc "
                        + "bạn không có quyền chỉnh sửa."
                );

                redirectOrders(request, response);
                return;
            }

            request.setAttribute("review", review);

            request.getRequestDispatcher(
                    "/WEB-INF/review/edit.jsp"
            ).forward(request, response);

        } catch (NumberFormatException e) {

            setError(
                    request,
                    "Review ID không hợp lệ."
            );

            redirectOrders(request, response);
        }
    }

    // =====================================================
    // 9. UPDATE REVIEW
    // =====================================================
    private void updateReview(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        int reviewId;
        int rating;

        try {

            reviewId = Integer.parseInt(
                    request.getParameter("reviewId")
            );

            rating = Integer.parseInt(
                    request.getParameter("rating")
            );

        } catch (NumberFormatException e) {

            setError(
                    request,
                    "Dữ liệu đánh giá không hợp lệ."
            );

            redirectOrders(request, response);
            return;
        }

        ProductReview review
                = reviewDAO.getReviewByIdAndUserId(
                        reviewId,
                        user.getAccountId()
                );

        if (review == null) {

            setError(
                    request,
                    "Bạn không có quyền sửa đánh giá này."
            );

            redirectOrders(request, response);
            return;
        }

        String comment
                = request.getParameter("comment");

        if (rating < 1 || rating > 5
                || (comment != null
                && comment.length() > 2000)) {

            setError(
                    request,
                    "Số sao hoặc nội dung đánh giá không hợp lệ."
            );

            redirectEdit(request, response, reviewId);
            return;
        }

        if (containsSpam(comment)) {

            setError(
                    request,
                    "Nội dung đánh giá có dấu hiệu spam "
                    + "hoặc chứa liên kết quảng cáo."
            );

            redirectEdit(request, response, reviewId);
            return;
        }

        review.setRating(rating);
        review.setComment(comment);

        String[] removalValues
                = request.getParameterValues("removeImages");

        List<String> toRemove = removalValues == null
                ? new ArrayList<>()
                : Arrays.asList(removalValues);

        Set<String> uniqueRemoval
                = new HashSet<>(toRemove);

        List<String> oldImages = review.getImages() == null
                ? new ArrayList<>()
                : new ArrayList<>(review.getImages());

        if (uniqueRemoval.size() != toRemove.size()
                || !new HashSet<>(oldImages)
                        .containsAll(uniqueRemoval)) {

            setError(
                    request,
                    "Danh sách ảnh cần xóa không hợp lệ."
            );

            redirectEdit(request, response, reviewId);
            return;
        }

        List<Path> uploadedFiles = new ArrayList<>();

        List<String> newImageUrls = new ArrayList<>();

        boolean committed = false;

        try {

            int keptCount
                    = oldImages.size() - uniqueRemoval.size();

            List<Part> newParts = getImageParts(request);

            validateImageParts(newParts, keptCount);

            if (!newParts.isEmpty()) {

                Path directory = getUploadDirectory();

                for (Part part : newParts) {

                    String fileName = UUID.randomUUID()
                            + getFileExtension(
                                    part.getSubmittedFileName()
                            );

                    Path file = directory.resolve(fileName);

                    uploadedFiles.add(file);

                    try (InputStream input
                            = part.getInputStream()) {

                        Files.copy(input, file);
                    }

                    newImageUrls.add(
                            "/uploads/reviews/" + fileName
                    );
                }
            }

            // Rating, comment và thông tin ảnh được cập nhật
            // trong cùng Transaction tại DAO.
            if (!reviewDAO.updateReviewWithImages(
                    review,
                    toRemove,
                    newImageUrls)) {

                throw new IllegalArgumentException(
                        "Đánh giá không còn tồn tại hoặc "
                        + "bạn không có quyền sửa."
                );
            }

            committed = true;

            // Chỉ xóa ảnh cũ sau khi Database đã commit.
            for (String oldUrl : toRemove) {

                deleteLocalReviewImage(oldUrl);
            }

            request.getSession().removeAttribute(
                    "errorMessage"
            );

            setSuccess(
                    request,
                    "Cập nhật đánh giá và hình ảnh thành công."
            );

            redirectCreate(
                    request,
                    response,
                    review.getOrderItemId()
            );

        } catch (IllegalArgumentException e) {

            setError(request, e.getMessage());

            redirectEdit(request, response, reviewId);

        } catch (Exception e) {

            getServletContext().log(
                    "Không thể cập nhật review " + reviewId,
                    e
            );

            setError(
                    request,
                    "Có lỗi khi cập nhật đánh giá hoặc hình ảnh."
            );

            redirectEdit(request, response, reviewId);

        } finally {

            if (!committed) {

                for (Path file : uploadedFiles) {

                    deleteUploadedFile(file);
                }
            }
        }
    }

    // =====================================================
    // 10. SHOW DELETE REVIEW
    // =====================================================
    private void showDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws ServletException, IOException {

        try {

            int reviewId = Integer.parseInt(
                    request.getParameter("id")
            );

            ProductReview review
                    = reviewDAO.getReviewByIdAndUserId(
                            reviewId,
                            user.getAccountId()
                    );

            if (review == null) {

                setError(
                        request,
                        "Không tìm thấy đánh giá hoặc "
                        + "bạn không có quyền xóa."
                );

                redirectOrders(request, response);
                return;
            }

            request.setAttribute("review", review);

            request.getRequestDispatcher(
                    "/WEB-INF/review/delete.jsp"
            ).forward(request, response);

        } catch (NumberFormatException e) {

            setError(
                    request,
                    "Review ID không hợp lệ."
            );

            redirectOrders(request, response);
        }
    }

    // =====================================================
    // 11. DELETE REVIEW
    // =====================================================
    private void deleteReview(
            HttpServletRequest request,
            HttpServletResponse response,
            Account user)
            throws IOException {

        try {

            int reviewId = Integer.parseInt(
                    request.getParameter("reviewId")
            );

            ProductReview review
                    = reviewDAO.getReviewByIdAndUserId(
                            reviewId,
                            user.getAccountId()
                    );

            if (review == null) {

                setError(
                        request,
                        "Bạn không có quyền xóa đánh giá này."
                );

                redirectOrders(request, response);
                return;
            }

            boolean success = reviewDAO.deleteReview(
                    reviewId,
                    user.getAccountId()
            );

            if (success) {

                // Chỉ xóa file ảnh khi dữ liệu
                // trong Database đã được xóa.
                if (review.getImages() != null) {

                    for (String image : review.getImages()) {

                        deleteLocalReviewImage(image);
                    }
                }

                setSuccess(
                        request,
                        "Xóa đánh giá thành công."
                );

            } else {

                setError(
                        request,
                        "Không thể xóa đánh giá."
                );
            }

            redirectOrders(request, response);

        } catch (Exception e) {

            getServletContext().log(
                    "Lỗi xóa đánh giá", e
            );

            setError(
                    request,
                    "Có lỗi xảy ra khi xóa đánh giá."
            );

            redirectOrders(request, response);
        }
    }

    // =====================================================
    // 12. GET IMAGE PARTS
    // =====================================================
    private List<Part> getImageParts(
            HttpServletRequest request)
            throws IOException, ServletException {

        List<Part> parts = new ArrayList<>();

        for (Part part : request.getParts()) {

            if ("images".equals(part.getName())
                    && part.getSize() > 0) {

                parts.add(part);
            }
        }

        return parts;
    }

    // =====================================================
    // 13. VALIDATE IMAGES
    // =====================================================
    private void validateImageParts(
            List<Part> parts,
            int keptCount)
            throws IOException {

        if (keptCount < 0
                || keptCount + parts.size() > 3) {

            throw new IllegalArgumentException(
                    "Mỗi đánh giá chỉ có tối đa 3 ảnh."
            );
        }

        for (Part part : parts) {

            String extension = getFileExtension(
                    part.getSubmittedFileName()
            );

            if (!isAllowedImage(extension)
                    || part.getSize() > 5L * 1024 * 1024
                    || !isRealImage(part, extension)) {

                throw new IllegalArgumentException(
                        "Ảnh không hợp lệ. Chỉ nhận JPG, PNG, WEBP "
                        + "(tối đa 5MB/ảnh)."
                );
            }
        }
    }

    // =====================================================
    // 14. SAVE REVIEW IMAGES
    // =====================================================
    private void saveReviewImages(
            List<Part> parts,
            int reviewId)
            throws IOException {

        if (parts.isEmpty()) {
            return;
        }

        Path directory = getUploadDirectory();

        for (Part part : parts) {

            String extension = getFileExtension(
                    part.getSubmittedFileName()
            );

            String fileName
                    = UUID.randomUUID() + extension;

            Path savedFile
                    = directory.resolve(fileName);

            boolean imageSaved = false;

            try {

                try (InputStream input
                        = part.getInputStream()) {

                    Files.copy(input, savedFile);
                }

                imageSaved = reviewDAO.insertReviewImage(
                        reviewId,
                        "/uploads/reviews/" + fileName
                );

                if (!imageSaved) {

                    throw new IOException(
                            "Không lưu được thông tin ảnh đánh giá."
                    );
                }

            } finally {

                if (!imageSaved) {

                    deleteUploadedFile(savedFile);
                }
            }
        }
    }

    // =====================================================
    // 15. CHECK IMAGE SIGNATURE
    // =====================================================
    private boolean isRealImage(
            Part part,
            String extension)
            throws IOException {

        byte[] header = new byte[12];

        int size = 0;

        try (InputStream in = part.getInputStream()) {

            while (size < header.length) {

                int count = in.read(
                        header,
                        size,
                        header.length - size
                );

                if (count <= 0) {
                    break;
                }

                size += count;
            }
        }

        // JPEG
        if ((".jpg".equals(extension)
                || ".jpeg".equals(extension))
                && size >= 3) {

            return (header[0] & 0xff) == 0xff
                    && (header[1] & 0xff) == 0xd8
                    && (header[2] & 0xff) == 0xff;
        }

        // PNG
        if (".png".equals(extension) && size >= 8) {

            int[] png = {
                137, 80, 78, 71, 13, 10, 26, 10
            };

            for (int i = 0; i < png.length; i++) {

                if ((header[i] & 0xff) != png[i]) {
                    return false;
                }
            }

            return true;
        }

        // WEBP
        if (".webp".equals(extension)
                && size >= 12) {

            return header[0] == 'R'
                    && header[1] == 'I'
                    && header[2] == 'F'
                    && header[3] == 'F'
                    && header[8] == 'W'
                    && header[9] == 'E'
                    && header[10] == 'B'
                    && header[11] == 'P';
        }

        return false;
    }

    // =====================================================
    // 16. GET UPLOAD DIRECTORY
    // =====================================================
    private Path getUploadDirectory()
            throws IOException {

        String folder = getServletContext()
                .getRealPath("/uploads/reviews");

        if (folder == null) {

            throw new IOException(
                    "Không xác định được thư mục lưu ảnh."
            );
        }

        Path directory = Paths.get(folder)
                .toAbsolutePath()
                .normalize();

        Files.createDirectories(directory);

        return directory;
    }

    // =====================================================
    // 17. DELETE LOCAL REVIEW IMAGE
    // =====================================================
    private void deleteLocalReviewImage(
            String imageUrl) {

        if (imageUrl == null
                || !imageUrl.startsWith(
                        "/uploads/reviews/")) {

            return;
        }

        String fileName = imageUrl.substring(
                "/uploads/reviews/".length()
        );

        if (!fileName.matches(
                "[a-fA-F0-9-]{36}\\.(?:jpg|jpeg|png|webp)")) {

            return;
        }

        String folder = getServletContext()
                .getRealPath("/uploads/reviews");

        if (folder == null) {
            return;
        }

        Path directory = Paths.get(folder)
                .toAbsolutePath()
                .normalize();

        Path file = directory.resolve(fileName)
                .normalize();

        if (file.startsWith(directory)) {

            deleteUploadedFile(file);
        }
    }

    private void deleteUploadedFile(Path file) {

        try {

            Files.deleteIfExists(file);

        } catch (IOException e) {

            getServletContext().log(
                    "Không thể xóa file ảnh: " + file,
                    e
            );
        }
    }

    // =====================================================
    // 18. FILE HELPERS
    // =====================================================
    private String getFileExtension(
            String fileName) {

        if (fileName == null) {
            return "";
        }

        int dot = fileName.lastIndexOf('.');

        if (dot < 0) {
            return "";
        }

        return fileName.substring(dot)
                .toLowerCase(Locale.ROOT);
    }

    private boolean isAllowedImage(
            String extension) {

        return ".jpg".equals(extension)
                || ".jpeg".equals(extension)
                || ".png".equals(extension)
                || ".webp".equals(extension);
    }

    // =====================================================
    // 19. MESSAGE HELPERS
    // =====================================================
    private void setSuccess(
            HttpServletRequest request,
            String message) {

        request.getSession().setAttribute(
                "successMessage",
                message
        );
    }

    private void setError(
            HttpServletRequest request,
            String message) {

        request.getSession().setAttribute(
                "errorMessage",
                message
        );
    }

    // =====================================================
    // 20. REDIRECT HELPERS
    // =====================================================
    private void redirectCreate(
            HttpServletRequest request,
            HttpServletResponse response,
            int orderItemId)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/review?view=create&orderItemId="
                + orderItemId
        );
    }

    private void redirectEdit(
            HttpServletRequest request,
            HttpServletResponse response,
            int reviewId)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/review?view=edit&id="
                + reviewId
        );
    }

    private void redirectOrders(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/my-orders"
        );
    }

    // =====================================================
    // 21. CHECK SPAM
    // =====================================================
    private boolean containsSpam(
            String comment) {

        if (comment == null
                || comment.trim().isEmpty()) {

            return false;
        }

        String text = comment.trim();

        if (text.matches(
                "(?is).*\\b(?:https?://|www\\.).*")) {

            return true;
        }

        if (text.matches(
                "(?s).*(.)\\1{29,}.*")) {

            return true;
        }

        return false;
    }

// Customer chi duoc xem danh gia cua chinh minh
    private void showList(
            HttpServletRequest request,
            HttpServletResponse response,
            Customer customer)
            throws ServletException, IOException {

        try {

            request.setAttribute(
                    "myReviews",
                    reviewDAO.getReviewsByCustomerAccountId(
                            customer.getAccountId()
                    )
            );

            request.getRequestDispatcher(
                    "/WEB-INF/review/list.jsp"
            ).forward(request, response);

        } catch (SQLException ex) {

            throw new ServletException(
                    "Không thể tải danh sách đánh giá của bạn.",
                    ex
            );
        }
    }
}
