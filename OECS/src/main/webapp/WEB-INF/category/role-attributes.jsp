<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>
<%@taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@include file="/WEB-INF/include/header.jsp" %>
<div class="management-screen">
<div class="management-list-page">

<c:set var="variantMode" value="${managedRole == 'VARIANT'}" />
<c:choose><c:when test="${param.screen eq 'create' or param.screen eq 'edit'}"><%@include file="/WEB-INF/category/attribute-form.jspf"%></c:when><c:otherwise>
<div class="d-flex flex-column flex-lg-row align-items-start align-items-lg-center justify-content-between gap-3 mb-4 management-page-heading">
    <div>
        <h3 class="fw-bold text-dark mt-2 mb-1">
            <c:choose>
                <c:when test="${variantMode}">Quản lý thuộc tính biến thể</c:when>
                <c:otherwise>Quản lý thông số kỹ thuật</c:otherwise>
            </c:choose>
        </h3>
        <p class="text-muted fs-7 mb-0">
            <c:choose>
                <c:when test="${variantMode}">Cấu hình thuộc tính để tạo SKU theo danh mục.</c:when>
                <c:otherwise>Cấu hình thông số kỹ thuật hiển thị trên sản phẩm và trang chi tiết.</c:otherwise>
            </c:choose>
        </p>
    </div>

    <c:if test="${selectedCategoryId ne 0}"><a class="btn btn-primary management-create" href="${pageContext.request.contextPath}/category?view=${variantMode ? 'variantAttributes' : 'specificationAttributes'}&amp;categoryId=${selectedCategoryId}&amp;screen=create"><i class="bi bi-plus-lg" aria-hidden="true"></i>Tạo thuộc tính mới</a></c:if>
</div>
<%-- Thống kê thuộc tính --%>
<c:set var="assignedAttributeCount" value="${0}" />

<c:forEach items="${roleAttributeList}" var="statAttr">
    <c:set var="statMapping" value="${roleMappingById[statAttr.attributeId]}" />

    <c:if test="${not empty statMapping
                  and (statMapping.attributeType == managedRole
                  or statMapping.attributeType == 'BOTH')}">

          <c:set var="assignedAttributeCount" value="${assignedAttributeCount + 1}" />
    </c:if>
</c:forEach>

<div class="row g-3 mb-4 management-summary">
    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Tổng thuộc tính</span>
                <span class="badge bg-primary-subtle text-primary rounded-pill">
                    <i class="bi bi-sliders"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${not empty roleAttributeList ? fn:length(roleAttributeList) : 0}</span>
                <span class="text-muted fs-7 ms-2">trong danh sách</span>
            </div>
        </div>
    </div>

    <div class="col-12 col-md-4">
        <div class="stat-card h-100">
            <div class="d-flex justify-content-between align-items-center">
                <span class="text-muted fs-7 fw-medium">Đã gán</span>
                <span class="badge bg-success-subtle text-success rounded-pill">
                    <i class="bi bi-check-circle"></i>
                </span>
            </div>
            <div class="mt-2">
                <span class="fs-3 fw-bold text-dark">${assignedAttributeCount}</span>
                <span class="text-success fs-7 ms-2">${variantMode ? 'thuộc tính biến thể' : 'thông số kỹ thuật'}</span>
            </div>
        </div>
    </div>


</div>
<c:if test="${param.roleSaved == '1'}">
    <div class="alert alert-success">
        <c:choose>
            <c:when test="${param.hardDeleted == '1'}">
                Đã xóa vĩnh viễn thuộc tính khỏi ATTRIBUTE và gỡ toàn bộ cấu hình danh mục của thuộc tính đó.
            </c:when>
            <c:when test="${param.definitionOnly == '1'}">
                Đã tạo thuộc tính trong kho ATTRIBUTE. Thuộc tính <strong>chưa gán vào danh mục</strong>
                và chưa thay đổi Product/SKU hiện có.
            </c:when>
            <c:otherwise>
                Đã lưu thay đổi thành công.
                <c:if test="${variantMode}">
                    Thuộc tính biến thể mới đã gán sẽ xuất hiện ở form tạo/sửa SKU của danh mục.
                    SKU cũ chưa có giá trị mới sẽ được giữ nguyên.
                </c:if>
            </c:otherwise>
        </c:choose>
    </div>
</c:if>
<c:if test="${not empty roleErrorMessage}">
    <div class="alert alert-danger" role="alert"><c:out value="${roleErrorMessage}"/></div>
</c:if>

<div class="card-custom overflow-hidden mb-3">
    <div class="p-3">
        <form method="get" action="${pageContext.request.contextPath}/category"
              class="management-filters">
<input type="hidden" name="view" value="${managedRoleView}"/>
<label class="management-filter-field management-filter-search"><span>Từ khóa</span><span class="management-filter-input"><i class="bi bi-search" aria-hidden="true"></i><input type="search" class="form-control" id="role-keyword" name="keyword"
                           maxlength="100" placeholder="RAM, Màu sắc, Pin..."
                           value="${fn:escapeXml(roleKeyword)}"/></span></label><label class="management-filter-field"><span>Danh mục</span><select class="form-select" name="categoryId" id="role-category" required>
                    <c:forEach items="${roleCategoryList}" var="cat">
                        <option value="${cat.categoryId}"
                                ${cat.categoryId == selectedCategoryId ? 'selected' : ''}>
                            <c:out value="${cat.categoryName}"/>
                        </option>
                    </c:forEach>
                </select></label><div class="management-filter-actions"><button type="submit" class="btn btn-primary management-filter-apply"><i class="bi bi-funnel" aria-hidden="true"></i>Lọc</button><a class="btn btn-outline-secondary management-filter-reset" href="${pageContext.request.contextPath}/category?view=${managedRoleView}&amp;categoryId=${selectedCategoryId}"><i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>Đặt lại</a></div>
</form>
    </div>
</div>

<c:choose>
    <c:when test="${selectedCategoryId == 0}">
        <div class="alert alert-warning">Chưa có danh mục con. Hãy tạo danh mục con trước khi cấu hình.</div>
    </c:when>
    <c:otherwise>



        <div class="card-custom overflow-hidden">
            <div class="table-responsive">
                <table class="table table-custom align-middle mb-0">
                    <thead>
                        <tr>
                            <th scope="col" class="text-nowrap">MÃ ID</th>
                            <th scope="col" style="min-width: 160px;">THUỘC TÍNH</th>
                            <th scope="col" class="text-nowrap">KIỂU</th>
                            <th scope="col" class="text-nowrap">ĐƠN VỊ</th>
                            <th scope="col" class="text-nowrap">VAI TRÒ</th>
                            <th scope="col" style="min-width: 130px;">NHÓM / THỨ TỰ</th>
                            <th scope="col" class="text-end text-nowrap">THAO TÁC</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach items="${roleAttributeList}" var="attr">
                            <c:set var="mapping" value="${roleMappingById[attr.attributeId]}"/>
                            <c:set var="rolePresent" value="${not empty mapping and (mapping.attributeType == managedRole or mapping.attributeType == 'BOTH')}"/>
                            <c:set var="roleShared" value="${not empty mapping and mapping.attributeType == 'BOTH'}"/>
                            <tr>
                                <td><span class="badge bg-light text-secondary border">#${attr.attributeId}</span></td>
                                <td>
                                    <span class="fw-semibold"><c:out value="${attr.attributeName}"/></span>
                                    <c:if test="${not attr.active}">
                                        <span class="badge rounded-pill bg-secondary-subtle text-secondary border border-secondary-subtle">Ngừng sử dụng</span>
                                    </c:if>
                                </td>
                                <td><span class="badge bg-light text-secondary border"><c:out value="${attr.dataType}"/></span></td>
                                <td><c:out value="${attr.unit}" default="—"/></td>
                                <td>
                                    <c:choose>
                                        <c:when test="${empty mapping}">
                                            <span class="text-muted small">Chưa gán</span>
                                        </c:when>
                                        <c:when test="${roleShared}">
                                            <span class="badge rounded-pill bg-warning-subtle text-warning-emphasis border border-warning-subtle">BOTH</span>
                                        </c:when>
                                        <c:when test="${rolePresent}">
                                            <span class="badge rounded-pill bg-success-subtle text-success border border-success-subtle">Đã gán</span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge rounded-pill bg-light border text-secondary">
                                                <c:out value="${mapping.attributeType}"/>
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <td>
                                    <c:if test="${not empty mapping}">
                                        <span><c:out value="${mapping.groupName}"/></span>
                                        <small class="text-muted"> (#${mapping.displayOrder})</small>
                                    </c:if>
                                    <c:if test="${empty mapping}">—</c:if>
                                    </td>
                                    <td class="text-end">
                                    <div class="d-flex justify-content-end align-items-center gap-2">
                                        <c:choose>
                                            <c:when test="${not attr.active}">
                                                <small class="text-muted">Không thể gán khi đã ngừng sử dụng</small>
                                            </c:when>
                                            <c:otherwise>
                                                <a class="management-action" href="${pageContext.request.contextPath}/category?view=${variantMode ? 'variantAttributes' : 'specificationAttributes'}&amp;categoryId=${selectedCategoryId}&amp;screen=edit&amp;itemId=${attr.attributeId}" title="Chỉnh sửa thuộc tính" aria-label="Chỉnh sửa thuộc tính" ><i class="bi bi-pencil-square" aria-hidden="true"></i><span class="visually-hidden">Chỉnh sửa thuộc tính</span></a>
                                                <c:if test="${rolePresent}">
                                                    <form class="m-0" method="post" action="${pageContext.request.contextPath}/category"
                                                          onsubmit="return confirm('Gỡ vai trò này khỏi danh mục? Dữ liệu đã dùng sẽ được bảo vệ.');">
                                                        <input type="hidden" name="action" value="removeRoleMapping"/>
                                                        <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                                                        <input type="hidden" name="attributeId" value="${attr.attributeId}"/>
                                                        <input type="hidden" name="role" value="${managedRole}"/>
                                                        <input type="hidden" name="expectedSignature"
                                                               value="${roleSignatureById[attr.attributeId]}"/>
                                                        <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                                                        <button class="btn btn-sm btn-light border text-danger management-action management-action-danger" type="submit" title="Gỡ vai trò này" aria-label="Gỡ vai trò này"><i class="bi bi-link-45deg" aria-hidden="true"></i><span class="visually-hidden">Gỡ vai trò này</span></button>
                                                    </form>

                                                </c:if>
                                            </c:otherwise>
                                        </c:choose>
                                        <form class="m-0" method="post" action="${pageContext.request.contextPath}/category"
                                              data-attribute-name="<c:out value='${attr.attributeName}'/>"
                                              onsubmit="return confirmAttributeHardDelete(this);">
                                            <input type="hidden" name="action" value="hardDeleteAttribute"/>
                                            <input type="hidden" name="role" value="${managedRole}"/>
                                            <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                                            <input type="hidden" name="attributeId" value="${attr.attributeId}"/>
                                            <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                                            <input type="hidden" name="confirmedAttributeName" value=""/>
                                            <button type="submit" class="btn btn-sm btn-light text-danger border rounded-2 management-action management-action-danger"
                                                    title="Xóa vĩnh viễn thuộc tính" aria-label="Xóa vĩnh viễn thuộc tính"><i class="bi bi-trash" aria-hidden="true"></i><span class="visually-hidden">Xóa vĩnh viễn thuộc tính</span></button>
                                        </form>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty roleAttributeList}">
                            <tr><td colspan="7" class="text-center text-muted py-5">
                                    Không tìm thấy thuộc tính. Hãy tạo thuộc tính mới ở phía trên.
                                </td></tr>
                            </c:if>
                    </tbody>
                </table>
            </div>
        </div>

    </c:otherwise>
</c:choose>


</c:otherwise></c:choose>
<script>
    function confirmAttributeHardDelete(form) {
        var name = form.getAttribute('data-attribute-name');
        var answer = window.prompt(
                'XÓA VĨNH VIỄN thuộc tính "' + name + '" khỏi toàn hệ thống?\n'
                + 'Mọi liên kết của nó với danh mục sẽ bị gỡ.\n'
                + 'Nếu đã có giá trị Product/SKU, hệ thống sẽ không cho xóa.\n\n'
                + 'Để xác nhận, nhập chính xác tên thuộc tính:');
        if (answer === null || answer !== name) {
            if (answer !== null)
                window.alert('Tên xác nhận không khớp. Đã hủy thao tác.');
            return false;
        }
        form.elements['confirmedAttributeName'].value = answer;
        return true;
    }
</script>

</div>

</div>
<%@include file="/WEB-INF/include/footer.jsp" %>
