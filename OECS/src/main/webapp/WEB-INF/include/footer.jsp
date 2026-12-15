<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
    </main>

    <footer class="py-4 mt-auto border-top text-center text-muted bg-transparent">
        <div class="container">
            <p class="mb-1 fw-medium">&copy; 2026 OECS Store Management.</p>
            <small>Được tối ưu hóa cho trải nghiệm quản trị E-Commerce.</small>
        </div>
    </footer>

    <c:if test="${not oecsNavigationPilot}">
        <script src="${pageContext.request.contextPath}/assets/js/bootstrap.bundle.js" data-turbo-eval="false"></script>
    </c:if>
</body>
</html>
