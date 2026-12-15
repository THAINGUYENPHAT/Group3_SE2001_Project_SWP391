package controller;

import dao.VoucherDAO;
import service.AuditLogService;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import model.Account;
import model.Voucher;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import model.Employee;
import java.util.UUID;

@WebServlet(
        name = "VoucherServlet", urlPatterns = {"/staff/voucher"}
)
public class VoucherServlet extends HttpServlet {

    private final AuditLogService auditLogService
            = new AuditLogService();

    private VoucherDAO voucherDAO;

    private final DateTimeFormatter formatter
            = DateTimeFormatter.ofPattern(
                    "yyyy-MM-dd'T'HH:mm"
            );

    private void ensureVoucherToken(HttpSession session) {
        if (session.getAttribute("voucherCsrfToken") == null) {
            session.setAttribute(
                    "voucherCsrfToken",
                    UUID.randomUUID().toString()
            );
        }
    }

    private boolean validVoucherToken(HttpServletRequest request) {
        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        String expected
                = (String) session.getAttribute("voucherCsrfToken");

        String actual = request.getParameter("csrfToken");

        return expected != null && expected.equals(actual);
    }

    @Override
    public void init()
            throws ServletException {

        voucherDAO
                = new VoucherDAO();
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding(
                "UTF-8"
        );

        if (!checkStaff(request, response)) {
            return;
        }
        ensureVoucherToken(request.getSession(false));

        String view
                = request.getParameter(
                        "view"
                );

        if (view == null
                || view.trim().isEmpty()) {

            view = "list";
        }

        if ("create".equals(view)
                || "edit".equals(view)
                || "delete".equals(view)) {
            if (!requireAdmin(request, response)) {
                return;
            }
        }

        switch (view) {

            case "create":

                showCreate(
                        request,
                        response
                );

                break;

            case "edit":

                showEdit(
                        request,
                        response
                );

                break;

            case "delete":

                showDelete(request, response);

                break;
            case "usage":

                showUsage(
                        request,
                        response
                );

                break;

            case "list":

            default:

                showList(
                        request,
                        response
                );

                break;
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding(
                "UTF-8"
        );

        if (!requireAdmin(request, response)) {
            return;
        }
        if (!validVoucherToken(request)) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "CSRF token không hợp lệ. Vui lòng tải lại trang."
            );
            return;
        }

        String action
                = request.getParameter(
                        "action"
                );

        if (action == null
                || action.trim().isEmpty()) {

            redirectList(
                    request,
                    response
            );

            return;
        }

        switch (action) {

            case "create":

                createVoucher(
                        request,
                        response
                );

                break;

            case "update":

                updateVoucher(
                        request,
                        response
                );

                break;

            case "delete":

                deleteVoucher(request, response);

                break;

            default:

                redirectList(
                        request,
                        response
                );

                break;
        }
    }

    private boolean checkStaff(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session
                = request.getSession(false);

        if (session == null) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/login"
            );

            return false;
        }

        Object value
                = session.getAttribute(
                        "loggedInUser"
                );

        if (!(value instanceof Employee)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/login"
            );

            return false;
        }

        Employee loggedInUser
                = (Employee) value;

        if (!loggedInUser.isActive()
                || !loggedInUser.isAdminOrStaff()) {

            session.setAttribute(
                    "toastMessage",
                    "Chỉ Admin và Staff mới có quyền quản lý Voucher!"
            );

            session.setAttribute(
                    "toastType",
                    "error"
            );

            response.sendRedirect(
                    request.getContextPath()
                    + "/home"
            );

            return false;
        }

        return true;
    }

    private void showList(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        String status = request.getParameter("status");

        if (status == null) {
            status = "all";
        }

        status = status.trim().toLowerCase(Locale.ROOT);

        if (!"available".equals(status)
                && !"exhausted".equals(status)
                && !"upcoming".equals(status)
                && !"expired".equals(status)) {

            status = "all";
        }

        // Lấy danh sách voucher và trạng thái từ DAO
        List<Voucher> allVouchers = voucherDAO.getAllVouchers();
        List<Voucher> filteredVouchers = new ArrayList<>();

        int availableCount = 0;
        int exhaustedCount = 0;
        int upcomingCount = 0;
        int expiredCount = 0;

        for (Voucher voucher : allVouchers) {

            String voucherStatus
                    = voucher.getAvailabilityStatus();

            if ("AVAILABLE".equals(voucherStatus)) {
                availableCount++;
            }

            if ("EXHAUSTED".equals(voucherStatus)) {
                exhaustedCount++;
            }

            if ("UPCOMING".equals(voucherStatus)) {
                upcomingCount++;
            }

            if ("EXPIRED".equals(voucherStatus)) {
                expiredCount++;
            }

            // Chỉ đưa voucher đúng trạng thái vào danh sách
            if ("all".equals(status)
                    || status.equalsIgnoreCase(voucherStatus)) {

                filteredVouchers.add(voucher);
            }
        }

        request.setAttribute(
                "vouchers",
                filteredVouchers
        );

        request.setAttribute(
                "totalVoucherCount",
                allVouchers.size()
        );

        request.setAttribute(
                "voucherStatusFilter",
                status
        );

        request.setAttribute(
                "availableVoucherCount",
                availableCount
        );

        request.setAttribute(
                "exhaustedVoucherCount",
                exhaustedCount
        );

        request.setAttribute(
                "upcomingVoucherCount",
                upcomingCount
        );

        request.setAttribute(
                "expiredVoucherCount",
                expiredCount
        );

        // Giữ nguyên thống kê và lịch sử voucher
        request.setAttribute(
                "usedVoucherCount",
                voucherDAO.countUsedVouchers()
        );

        request.setAttribute(
                "recentVoucherUsages",
                voucherDAO.getRecentVoucherUsages()
        );

        request.getRequestDispatcher(
                "/WEB-INF/voucher/list.jsp"
        ).forward(request, response);
    }

    private void showUsage(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setAttribute(
                "voucherUsages",
                voucherDAO.getAllVoucherUsages()
        );

        request.getRequestDispatcher(
                "/WEB-INF/voucher/usage.jsp"
        ).forward(
                request,
                response
        );
    }

    private void showCreate(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.getRequestDispatcher(
                "/WEB-INF/voucher/create.jsp"
        ).forward(
                request,
                response
        );
    }

    private void createVoucher(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        try {

            Voucher voucher
                    = getVoucherFromRequest(
                            request
                    );

            String error
                    = validateVoucher(
                            voucher,
                            false
                    );

            if (error != null) {

                setErrorMessage(
                        request,
                        error
                );

                redirectCreate(
                        request,
                        response
                );

                return;
            }

            boolean success
                    = voucherDAO
                            .insertVoucher(
                                    voucher
                            );

            if (success) {

                setSuccessMessage(
                        request,
                        "Tạo Voucher thành công."
                );

                Account loggedInUser
                        = (Account) request.getSession()
                                .getAttribute("loggedInUser");

                auditLogService.log(
                        loggedInUser,
                        "CREATE_VOUCHER",
                        "VOUCHER",
                        null,
                        "Created voucher: " + voucher.getCode(),
                        request
                );

                redirectList(
                        request,
                        response
                );

            } else {

                setErrorMessage(
                        request,
                        "Không thể tạo Voucher."
                );

                redirectCreate(
                        request,
                        response
                );
            }

        } catch (Exception e) {

            e.printStackTrace();

            setErrorMessage(
                    request,
                    "Dữ liệu Voucher không hợp lệ."
            );

            redirectCreate(
                    request,
                    response
            );
        }
    }

    private void showEdit(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        try {

            int voucherId
                    = Integer.parseInt(
                            request.getParameter(
                                    "id"
                            )
                    );

            Voucher voucher
                    = voucherDAO
                            .getVoucherById(
                                    voucherId
                            );

            if (voucher == null) {

                setErrorMessage(
                        request,
                        "Không tìm thấy Voucher."
                );

                redirectList(
                        request,
                        response
                );

                return;
            }

            request.setAttribute(
                    "voucher",
                    voucher
            );

            if (voucher.getValidFrom()
                    != null) {

                request.setAttribute(
                        "validFromValue",
                        voucher
                                .getValidFrom()
                                .toLocalDateTime()
                                .format(
                                        formatter
                                )
                );
            }

            if (voucher.getValidTo()
                    != null) {

                request.setAttribute(
                        "validToValue",
                        voucher
                                .getValidTo()
                                .toLocalDateTime()
                                .format(
                                        formatter
                                )
                );
            }

            request.getRequestDispatcher(
                    "/WEB-INF/voucher/edit.jsp"
            ).forward(
                    request,
                    response
            );

        } catch (NumberFormatException e) {

            setErrorMessage(
                    request,
                    "ID Voucher không hợp lệ."
            );

            redirectList(
                    request,
                    response
            );
        }
    }

    private void updateVoucher(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        int voucherId = -1;

        try {

            voucherId
                    = Integer.parseInt(
                            request.getParameter(
                                    "voucherId"
                            )
                    );

            Voucher oldVoucher
                    = voucherDAO
                            .getVoucherById(
                                    voucherId
                            );

            if (oldVoucher == null) {

                setErrorMessage(
                        request,
                        "Voucher không tồn tại."
                );

                redirectList(
                        request,
                        response
                );

                return;
            }

            Voucher voucher
                    = getVoucherFromRequest(
                            request
                    );

            voucher.setVoucherId(
                    voucherId
            );

            String error
                    = validateVoucher(
                            voucher,
                            true
                    );

            if (error != null) {

                setErrorMessage(
                        request,
                        error
                );

                redirectEdit(
                        request,
                        response,
                        voucherId
                );

                return;
            }

            boolean success
                    = voucherDAO
                            .updateVoucher(
                                    voucher
                            );

            if (success) {

                setSuccessMessage(
                        request,
                        "Cập nhật Voucher thành công."
                );

                Account loggedInUser
                        = (Account) request.getSession()
                                .getAttribute("loggedInUser");

                auditLogService.log(
                        loggedInUser,
                        "UPDATE_VOUCHER",
                        "VOUCHER",
                        null,
                        "Updated voucher: " + voucher.getCode(),
                        request
                );

                redirectList(
                        request,
                        response
                );

            } else {

                setErrorMessage(
                        request,
                        "Cập nhật Voucher thất bại."
                );

                redirectEdit(
                        request,
                        response,
                        voucherId
                );
            }

        } catch (Exception e) {

            e.printStackTrace();

            setErrorMessage(
                    request,
                    "Dữ liệu Voucher không hợp lệ."
            );

            if (voucherId > 0) {

                redirectEdit(
                        request,
                        response,
                        voucherId
                );

            } else {

                redirectList(
                        request,
                        response
                );
            }
        }
    }

    private void showDelete(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        try {

            int voucherId
                    = Integer.parseInt(
                            request.getParameter(
                                    "id"
                            )
                    );

            Voucher voucher
                    = voucherDAO
                            .getVoucherById(
                                    voucherId
                            );

            if (voucher == null) {

                setErrorMessage(
                        request,
                        "Không tìm thấy Voucher."
                );

                redirectList(
                        request,
                        response
                );

                return;
            }

            request.setAttribute(
                    "voucher",
                    voucher
            );

            request.getRequestDispatcher(
                    "/WEB-INF/voucher/delete.jsp"
            ).forward(
                    request,
                    response
            );

        } catch (NumberFormatException e) {

            setErrorMessage(
                    request,
                    "ID Voucher không hợp lệ."
            );

            redirectList(
                    request,
                    response
            );
        }
    }

    private void deleteVoucher(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        try {

            int voucherId
                    = Integer.parseInt(
                            request.getParameter(
                                    "voucherId"
                            )
                    );

            Voucher voucher
                    = voucherDAO
                            .getVoucherById(
                                    voucherId
                            );

            if (voucher == null) {

                setErrorMessage(
                        request,
                        "Voucher không tồn tại."
                );

                redirectList(
                        request,
                        response
                );

                return;
            }

            boolean success
                    = voucherDAO
                            .deleteVoucher(
                                    voucherId
                            );

            if (success) {

                setSuccessMessage(
                        request,
                        "Xóa Voucher thành công."
                );

                Account loggedInUser
                        = (Account) request.getSession()
                                .getAttribute("loggedInUser");

                auditLogService.log(
                        loggedInUser,
                        "DELETE_VOUCHER",
                        "VOUCHER",
                        null,
                        "Deleted voucher: " + voucher.getCode(),
                        request
                );

            } else {

                setErrorMessage(
                        request,
                        "Không thể xóa Voucher."
                );
            }

        } catch (Exception e) {

            e.printStackTrace();

            setErrorMessage(
                    request,
                    "Không thể xóa Voucher. "
                    + "Voucher có thể đã được sử dụng trong đơn hàng."
            );
        }

        redirectList(
                request,
                response
        );
    }

    private Voucher getVoucherFromRequest(
            HttpServletRequest request) {

        Voucher voucher
                = new Voucher();

        String code
                = request.getParameter(
                        "code"
                );

        if (code != null) {

            code
                    = code.trim()
                            .toUpperCase();
        }

        voucher.setCode(
                code
        );

        String discountType
                = request.getParameter(
                        "discountType"
                );

        if (discountType != null) {

            discountType
                    = discountType
                            .trim()
                            .toUpperCase();
        }

        voucher.setDiscountType(
                discountType
        );

        double discountValue
                = Double.parseDouble(
                        request.getParameter(
                                "discountValue"
                        )
                );

        voucher.setDiscountValue(
                discountValue
        );

        double minOrderValue
                = Double.parseDouble(
                        request.getParameter(
                                "minOrderValue"
                        )
                );

        voucher.setMinOrderValue(
                minOrderValue
        );

        Timestamp validFrom
                = parseTimestamp(
                        request.getParameter(
                                "validFrom"
                        )
                );

        voucher.setValidFrom(
                validFrom
        );

        Timestamp validTo
                = parseTimestamp(
                        request.getParameter(
                                "validTo"
                        )
                );

        voucher.setValidTo(
                validTo
        );
        ;

        Double maxDiscount
                = parseNullableDouble(
                        request.getParameter(
                                "maxDiscount"
                        )
                );

        if ("AMOUNT".equalsIgnoreCase(
                discountType
        )) {

            voucher.setMaxDiscount(
                    null
            );

        } else {

            voucher.setMaxDiscount(
                    maxDiscount
            );
        }

        Integer usageLimit
                = parseNullableInteger(
                        request.getParameter(
                                "usageLimit"
                        )
                );

        voucher.setUsageLimit(
                usageLimit
        );

        Integer perUserLimit
                = parseNullableInteger(
                        request.getParameter(
                                "perUserLimit"
                        )
                );

        voucher.setPerUserLimit(
                perUserLimit
        );

        return voucher;
    }

    private String validateVoucher(
            Voucher voucher,
            boolean isUpdate) {

        if (voucher.getCode() == null
                || voucher.getCode()
                        .trim()
                        .isEmpty()) {

            return "Mã Voucher không được để trống.";
        }

        boolean duplicate;

        if (isUpdate) {

            duplicate
                    = voucherDAO
                            .existsCodeExceptId(
                                    voucher.getCode(),
                                    voucher.getVoucherId()
                            );

        } else {

            duplicate
                    = voucherDAO
                            .existsCode(
                                    voucher.getCode()
                            );
        }

        if (duplicate) {

            return "Mã Voucher đã tồn tại.";
        }

        if (!"AMOUNT".equalsIgnoreCase(
                voucher.getDiscountType()
        )
                && !"PERCENT".equalsIgnoreCase(
                        voucher.getDiscountType()
                )) {

            return "Loại giảm giá không hợp lệ.";
        }

        if (voucher.getDiscountValue()
                <= 0) {

            return "Giá trị giảm phải lớn hơn 0.";
        }

        if ("PERCENT".equalsIgnoreCase(
                voucher.getDiscountType()
        )
                && voucher.getDiscountValue()
                > 100) {

            return "Phần trăm giảm không được vượt quá 100%.";
        }

        if ("PERCENT".equalsIgnoreCase(
                voucher.getDiscountType()
        )
                && voucher.getMaxDiscount()
                != null
                && voucher.getMaxDiscount()
                <= 0) {

            return "Giảm tối đa phải lớn hơn 0.";
        }

        if (voucher.getMinOrderValue()
                < 0) {

            return "Giá trị đơn tối thiểu không hợp lệ.";
        }

        if (voucher.getValidFrom()
                == null
                || voucher.getValidTo()
                == null) {

            return "Thời gian Voucher không hợp lệ.";
        }

        if (!voucher
                .getValidTo()
                .after(
                        voucher.getValidFrom()
                )) {

            return "Thời gian kết thúc phải sau thời gian bắt đầu.";
        }

        if (voucher.getUsageLimit()
                != null
                && voucher.getUsageLimit()
                <= 0) {

            return "Tổng lượt sử dụng phải lớn hơn 0.";
        }

        if (voucher.getPerUserLimit()
                != null
                && voucher.getPerUserLimit()
                <= 0) {

            return "Giới hạn mỗi User phải lớn hơn 0.";
        }

        if (voucher.getUsageLimit()
                != null
                && voucher.getPerUserLimit()
                != null
                && voucher.getPerUserLimit()
                > voucher.getUsageLimit()) {

            return "Giới hạn mỗi User không được lớn hơn tổng lượt sử dụng.";
        }

        return null;
    }

    private Timestamp parseTimestamp(
            String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        LocalDateTime dateTime
                = LocalDateTime.parse(
                        value,
                        formatter
                );

        return Timestamp.valueOf(
                dateTime
        );
    }

    private Double parseNullableDouble(
            String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return Double.parseDouble(
                value.trim()
        );
    }

    private Integer parseNullableInteger(
            String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return null;
        }

        return Integer.parseInt(
                value.trim()
        );
    }

    private void setSuccessMessage(
            HttpServletRequest request,
            String message) {

        request.getSession()
                .setAttribute(
                        "successMessage",
                        message
                );
    }

    private void setErrorMessage(
            HttpServletRequest request,
            String message) {

        request.getSession()
                .setAttribute(
                        "errorMessage",
                        message
                );
    }

    private void redirectList(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/staff/voucher"
        );
    }

    private void redirectCreate(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/staff/voucher?view=create"
        );
    }

    private void redirectEdit(
            HttpServletRequest request,
            HttpServletResponse response,
            int voucherId)
            throws IOException {

        response.sendRedirect(
                request.getContextPath()
                + "/staff/voucher?view=edit&id="
                + voucherId
        );
    }

    private boolean requireAdmin(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        Object value = session == null
                ? null
                : session.getAttribute("loggedInUser");

        if (!(value instanceof Employee)
                || !((Employee) value).isActive()
                || !((Employee) value).isAdmin()) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Chỉ Admin mới được phép thêm, sửa hoặc xóa Voucher."
            );

            return false;
        }

        return true;
    }
}
