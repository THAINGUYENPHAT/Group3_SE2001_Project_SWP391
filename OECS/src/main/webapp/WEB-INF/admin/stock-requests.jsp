<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<div class="management-screen">
  <div class="management-list-page">
    <div class="management-page-heading">
      <div><h1>Yêu cầu nhập kho</h1><p>Yêu cầu Staff gửi khi đơn hàng thiếu hàng hoặc SKU khả dụng.</p></div>
    </div>
    <c:if test="${not empty sessionScope.successMessage}">
      <div class="alert alert-success" role="status"><c:out value="${sessionScope.successMessage}"/></div>
      <c:remove var="successMessage" scope="session"/>
    </c:if>
    <c:if test="${not empty sessionScope.errorMessage}">
      <div class="alert alert-warning" role="alert"><c:out value="${sessionScope.errorMessage}"/></div>
      <c:remove var="errorMessage" scope="session"/>
    </c:if>
    <div class="table-responsive">
      <table class="table table-bordered align-middle">
        <thead><tr><th>Đơn</th><th>Sản phẩm</th><th>SL đơn</th><th>Người báo</th><th>Thời điểm</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
        <tbody>
          <c:forEach var="q" items="${stockRequests}">
            <c:url var="inventoryUrl" value="/inventory"><c:param name="keyword" value="${q.product_name}"/></c:url>
            <tr>
              <td><a href="${pageContext.request.contextPath}/admin/orders/detail?id=${q.order_id}">#<c:out value="${q.order_id}"/></a></td>
              <td><c:out value="${q.product_name}"/> <small class="text-muted">Biến thể #<c:out value="${q.variant_id}"/></small></td>
              <td><c:out value="${q.order_quantity}"/></td>
              <td><c:out value="${q.full_name}"/></td>
              <td><c:out value="${q.requested_at}"/> UTC</td>
              <td><c:choose><c:when test="${q.status eq 'PENDING'}"><span class="badge bg-warning text-dark">Chờ tiếp nhận</span></c:when>
                <c:otherwise><span class="badge bg-success">Đã tiếp nhận</span></c:otherwise></c:choose></td>
              <td>
                <a class="btn btn-sm btn-outline-primary" href="<c:out value='${inventoryUrl}'/>">Xem tồn kho</a>
                <c:if test="${q.status eq 'PENDING'}">
                  <form method="post" action="${pageContext.request.contextPath}/admin/stock-requests" class="mt-2">
                    <input type="hidden" name="csrfToken" value="${sessionScope.stockRequestToken}">
                    <input type="hidden" name="requestId" value="${q.request_id}">
                    <button class="btn btn-sm btn-primary" type="submit">Tiếp nhận</button>
                  </form>
                </c:if>
              </td>
            </tr>
          </c:forEach>
          <c:if test="${empty stockRequests}"><tr><td colspan="7" class="text-muted">Chưa có yêu cầu nhập kho.</td></tr></c:if>
        </tbody>
      </table>
    </div>
    <p class="text-muted">Tiếp nhận chỉ ghi nhận Admin đã xem. Sau khi nhập hàng và cập nhật SKU, Staff có thể thử xác nhận lại đơn.</p>
  </div>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
