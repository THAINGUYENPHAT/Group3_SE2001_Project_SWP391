<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@include file="/WEB-INF/include/header.jsp"%>
<div class="container py-5 text-center">
    <h1 class="h4 mb-4" role="alert"><c:out value="${shopMessage}"/></h1>
    <div class="d-flex justify-content-center flex-wrap gap-2">
        <c:if test="${canRetry}">
            <a class="btn btn-primary" href="">Thử lại</a>
        </c:if>
        <a class="btn btn-outline-primary" href="${pageContext.request.contextPath}/shop">Xem danh sách sản phẩm</a>
    </div>
</div>
<%@include file="/WEB-INF/include/footer.jsp"%>
