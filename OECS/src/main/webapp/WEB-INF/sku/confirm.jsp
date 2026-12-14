<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<c:url var="skuPath" value="/product-sku"/>
<div class="container py-5">
    <section class="card mx-auto shadow-sm p-4" style="max-width:38rem">
        <h1 class="h4 mb-3">${permanent ? 'Xóa vĩnh viễn SKU?' : 'Ngừng bán SKU?'}</h1>
        <p class="fs-5 text-break"><strong><c:out value="${sku.skuCode}"/></strong> · SKU #${sku.skuId}</p>
        <p>Sản phẩm #${sku.productId} · Biến thể #${sku.variantId}<br>
            Trạng thái SKU hiện tại — ${sku.active ? 'Đang hoạt động' : 'Đã ngừng bán'}<br>
            Tồn kho của biến thể — ${sku.stockQuantity} · Giữ chỗ — ${sku.reservedQuantity}</p>
            <c:choose>
                <c:when test="${permanent}">
                <p class="alert alert-danger">Thao tác này không thể hoàn tác. Hệ thống sẽ kiểm tra lại tồn kho, giỏ hàng và lịch sử liên quan trước khi xóa.</p>
            </c:when>
            <c:otherwise>
                <p class="alert alert-warning">SKU sẽ ngừng hoạt động. Mã SKU và lịch sử vẫn được lưu.</p>
            </c:otherwise>
        </c:choose>
        <p>Trạng thái biến thể, số lượng tồn kho và các SKU khác giữ nguyên.</p>
        <form method="post" action="${skuPath}" class="d-flex gap-2 justify-content-end">
            <input type="hidden" name="productId" value="${sku.productId}">
            <input type="hidden" name="skuId" value="${sku.skuId}">
            <input type="hidden" name="action" value="${permanent ? 'hardDelete' : 'delete'}">
            <input type="hidden" name="deleteToken" value="<c:out value='${deleteToken}'/>">
            <a class="btn btn-outline-secondary" href="${skuPath}?productId=${sku.productId}">Hủy</a>
            <button class="btn btn-danger" type="submit" name="confirmed" value="yes">
                ${permanent ? 'Xác nhận xóa vĩnh viễn' : 'Xác nhận ngừng bán'}
            </button>
        </form>
    </section>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
