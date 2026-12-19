<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core" %>
<%@taglib prefix="fn" uri="jakarta.tags.functions" %>
<%@include file="/WEB-INF/include/header.jsp" %>
<c:choose>
<c:when test="${unifiedAttributes}">
<div class="management-screen"><div class="management-list-page">
    <div class="management-page-heading mb-4">
        <div><h3 class="fw-bold mb-1">Thuộc tính theo danh mục</h3>
        <p class="text-muted mb-0">Quản lý biến thể và thông số kỹ thuật theo từng danh mục.</p></div>
        <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/category?view=list">Danh sách danh mục</a>
    </div>
    <c:if test="${param.roleSaved eq '1'}"><div class="alert alert-success">Đã lưu thay đổi.</div></c:if>
    <c:if test="${not empty roleErrorMessage}"><div class="alert alert-danger"><c:out value="${roleErrorMessage}"/></div></c:if>
    <form class="card-custom p-3 mb-3" method="get" action="${pageContext.request.contextPath}/category">
        <input type="hidden" name="view" value="manageAttributes"/>
        <label for="attributeCategory" class="form-label fw-semibold">Danh mục</label>
        <select id="attributeCategory" class="form-select" name="categoryId" onchange="this.form.submit()">
            <c:forEach items="${roleCategoryList}" var="cat">
                <option value="${cat.categoryId}" ${cat.categoryId eq selectedCategoryId ? 'selected' : ''}><c:out value="${cat.categoryName}"/></option>
            </c:forEach>
        </select>
        <noscript><button class="btn btn-primary mt-2" type="submit">Xem</button></noscript>
    </form>
    <c:choose><c:when test="${selectedCategoryId eq 0}">
        <div class="alert alert-warning">Hãy tạo danh mục con trước khi cấu hình thuộc tính.</div>
    </c:when><c:otherwise>
        <c:if test="${not empty editingAttribute}">
        <section class="card-custom p-3 mb-3">
            <h4>Cấu hình <c:out value="${editingAttribute.attributeName}"/></h4>
            <form class="row g-3" method="post" action="${pageContext.request.contextPath}/category">
                <input type="hidden" name="action" value="saveRoleMapping"/>
                <input type="hidden" name="unified" value="1"/>
                <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                <input type="hidden" name="attributeId" value="${editingAttribute.attributeId}"/>
                <input type="hidden" name="role" value="${editingRole}"/>
                <input type="hidden" name="expectedSignature" value="${roleSignatureById[editingAttribute.attributeId]}"/>
                <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                <c:if test="${editingMapping.attributeType eq 'BOTH'}">
                    <input type="hidden" name="editShared" value="1"/>
                    <p class="text-muted mb-0">Cấu hình này dùng chung cho cả hai vai trò.</p>
                </c:if>
                <div class="col-md-6" data-group-picker data-current="${fn:escapeXml(editingMapping.groupName)}">
                    <label class="form-label">Nhóm hiển thị</label>
                    <input type="hidden" name="groupName" data-picker-value value="${fn:escapeXml(editingMapping.groupName)}"/>
                    <select class="form-select" data-picker-select>
                        <c:forEach items="${attributeGroups}" var="group"><option value="${fn:escapeXml(group)}"><c:out value="${group}"/></option></c:forEach>
                        <option value="__custom__">+ Nhóm khác</option>
                    </select>
                    <input class="form-control mt-2" data-picker-custom maxlength="100" placeholder="Nhập tên nhóm" hidden/>
                </div>
                <div class="col-md-3"><label class="form-label">Thứ tự</label><input class="form-control" name="displayOrder" type="number" min="0" required value="${editingMapping.displayOrder}"/></div>
                <div class="col-md-3 d-flex flex-column justify-content-end">
                    <label><input class="form-check-input me-1" type="checkbox" name="isRequired" value="1" ${editingMapping.required ? 'checked' : ''}/> Bắt buộc</label>
                </div>
                <div class="col-12"><button class="btn btn-primary">Lưu cấu hình</button>
                    <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/category?view=manageAttributes&amp;categoryId=${selectedCategoryId}">Hủy</a></div>
            </form>
            <c:if test="${editingMapping.attributeType ne 'BOTH'}">
            <details class="mt-3"><summary>Sửa tên, kiểu dữ liệu hoặc đơn vị</summary>
                <p class="text-muted small">Định nghĩa được dùng chung giữa các danh mục.</p>
                <form class="row g-3" method="post" action="${pageContext.request.contextPath}/category">
                    <input type="hidden" name="action" value="updateRoleDefinition"/>
                    <input type="hidden" name="unified" value="1"/>
                    <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                    <input type="hidden" name="attributeId" value="${editingAttribute.attributeId}"/>
                    <input type="hidden" name="role" value="${editingRole}"/>
                    <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                    <div class="col-md-5"><label class="form-label">Tên</label><input class="form-control" name="attributeName" required maxlength="100" value="${fn:escapeXml(editingAttribute.attributeName)}"/></div>
                    <div class="col-md-3"><label class="form-label">Kiểu dữ liệu</label><select class="form-select" name="dataType">
                        <c:forEach items="${fn:split('TEXT,NUMBER,BOOLEAN', ',')}" var="type"><option value="${type}" ${editingAttribute.dataType eq type ? 'selected' : ''}>${type eq 'TEXT' ? 'Văn bản' : type eq 'NUMBER' ? 'Số' : 'Có / Không'}</option></c:forEach>
                    </select></div>
                    <div class="col-md-4" data-unit-picker data-current="${fn:escapeXml(editingAttribute.unit)}">
                        <label class="form-label">Đơn vị</label><input type="hidden" name="unit" data-picker-value value="${fn:escapeXml(editingAttribute.unit)}"/>
                        <select class="form-select" data-picker-select></select>
                        <input class="form-control mt-2" data-picker-custom maxlength="30" placeholder="Nhập đơn vị" hidden/>
                    </div>
                    <div class="col-12"><button class="btn btn-outline-primary">Lưu định nghĩa</button></div>
                </form>
            </details>
            </c:if>
        </section>
        </c:if>
        <details class="card-custom p-3 mb-3">
            <summary class="fw-semibold text-primary" style="cursor:pointer">Thêm thuộc tính vào danh mục</summary>
            <form id="unifiedAttributeForm" class="row g-3 mt-1" method="post" action="${pageContext.request.contextPath}/category">
                <input type="hidden" name="action" value="saveRoleMapping"/>
                <input type="hidden" name="unified" value="1"/>
                <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                <input type="hidden" name="expectedSignature" value="NONE"/>
                <div class="col-md-4"><label class="form-label">Vai trò</label>
                    <select class="form-select" name="role"><option value="SPECIFICATION">Thông số kỹ thuật</option><option value="VARIANT">Biến thể</option></select></div>
                <div class="col-md-8"><label class="form-label" for="attributeSearch">Tìm thuộc tính có sẵn</label>
                    <input id="attributeSearch" type="search" class="form-control" placeholder="Nhập tên, ví dụ RAM, Màu sắc"/>
                </div>
                <div class="col-12"><label class="form-label">Thuộc tính</label>
                    <select class="form-select" name="attributeId" required>
                        <option value="" selected>Chọn thuộc tính</option>
                        <c:forEach items="${roleAttributeList}" var="attr">
                            <c:if test="${attr.active}">
                                <c:set var="mapping" value="${roleMappingById[attr.attributeId]}"/>
                                <option value="${attr.attributeId}" data-role="${fn:escapeXml(mapping.attributeType)}"
                                    data-signature="${roleSignatureById[attr.attributeId]}" data-group="${fn:escapeXml(mapping.groupName)}"
                                       data-order="${mapping.displayOrder}" data-required="${mapping.required}"
                                    data-type="${fn:escapeXml(attr.dataType)}" data-unit="${fn:escapeXml(attr.unit)}"><c:out value="${attr.attributeName}"/></option>
                            </c:if>
                        </c:forEach>
                        <option value="0">+ Tạo thuộc tính mới</option>
                    </select>
                    <p id="attributeInfo" class="form-text mb-0" hidden></p>
                </div>
                <div class="col-12" id="newAttributeFields" hidden>
                    <div class="row g-3">
                        <div class="col-md-5"><label class="form-label">Tên thuộc tính mới</label><input class="form-control" name="attributeName" maxlength="100" required/></div>
                        <div class="col-md-3"><label class="form-label">Kiểu dữ liệu</label><select class="form-select" name="dataType"><option value="TEXT">Văn bản</option><option value="NUMBER">Số</option><option value="BOOLEAN">Có / Không</option></select></div>
                        <div class="col-md-4" data-unit-picker data-current="">
                            <label class="form-label">Đơn vị</label><input type="hidden" name="unit" data-picker-value value=""/>
                            <select class="form-select" data-picker-select></select>
                            <input class="form-control mt-2" data-picker-custom maxlength="30" placeholder="Nhập đơn vị" hidden/>
                        </div>
                    </div>
                </div>
                <div class="col-md-6" data-group-picker data-current="Thông số kỹ thuật">
                    <label class="form-label">Nhóm hiển thị</label><input type="hidden" name="groupName" data-picker-value value="Thông số kỹ thuật"/>
                    <select class="form-select" data-picker-select>
                        <c:forEach items="${attributeGroups}" var="group"><option value="${fn:escapeXml(group)}"><c:out value="${group}"/></option></c:forEach>
                        <option value="__custom__">+ Nhóm khác</option>
                    </select>
                    <input class="form-control mt-2" data-picker-custom maxlength="100" placeholder="Nhập tên nhóm" hidden/>
                </div>
                <div class="col-md-3"><label class="form-label">Thứ tự</label><input class="form-control" type="number" min="0" name="displayOrder" value="${nextAttributeOrder}" required/></div>
                <div class="col-md-3 d-flex flex-column justify-content-end">
                    <label><input class="form-check-input me-1" type="checkbox" name="isRequired" value="1"/> Bắt buộc</label>
                </div>
                <div class="col-12"><button class="btn btn-primary" type="submit">Lưu thuộc tính</button></div>
            </form>
        </details>
        <div class="card-custom overflow-hidden"><div class="table-responsive">
            <table class="table table-custom align-middle mb-0">
                <thead><tr><th>Thuộc tính</th><th>Vai trò</th><th>Nhóm</th><th>Kiểu / Đơn vị</th><th>Thiết lập</th><th>Thao tác</th></tr></thead>
                <tbody><c:set var="mappedCount" value="${0}"/>
                <c:forEach items="${roleAttributeList}" var="attr">
                    <c:set var="mapping" value="${roleMappingById[attr.attributeId]}"/>
                    <c:if test="${not empty mapping}">
                        <c:set var="mappedCount" value="${mappedCount + 1}"/>
                        <tr>
                            <td class="fw-semibold"><c:out value="${attr.attributeName}"/></td>
                            <td><c:if test="${mapping.attributeType eq 'VARIANT' or mapping.attributeType eq 'BOTH'}"><span class="badge bg-primary-subtle text-primary">Biến thể</span></c:if>
                                <c:if test="${mapping.attributeType eq 'SPECIFICATION' or mapping.attributeType eq 'BOTH'}"><span class="badge bg-success-subtle text-success">Thông số</span></c:if></td>
                            <td><c:out value="${mapping.groupName}"/></td>
                            <td><c:out value="${attr.dataType}"/> / <c:out value="${attr.unit}" default="—"/></td>
                            <td><c:if test="${mapping.required}"><span class="badge bg-warning-subtle text-dark">Bắt buộc</span></c:if>
                            </td>
                            <td><a class="btn btn-sm btn-outline-primary mb-1" href="${pageContext.request.contextPath}/category?view=manageAttributes&amp;categoryId=${selectedCategoryId}&amp;editId=${attr.attributeId}&amp;role=${mapping.attributeType eq 'VARIANT' ? 'VARIANT' : 'SPECIFICATION'}">Chỉnh sửa</a>
                                <c:forEach items="${fn:split('VARIANT,SPECIFICATION', ',')}" var="role">
                                    <c:if test="${mapping.attributeType eq role or mapping.attributeType eq 'BOTH'}">
                                    <form class="mb-1" method="post" action="${pageContext.request.contextPath}/category" onsubmit="return OECSDialog.confirmSubmit(event, 'Gỡ vai trò này khỏi danh mục?', {title: 'Gỡ thuộc tính'});">
                                        <input type="hidden" name="action" value="removeRoleMapping"/>
                                        <input type="hidden" name="unified" value="1"/>
                                        <input type="hidden" name="categoryId" value="${selectedCategoryId}"/>
                                        <input type="hidden" name="attributeId" value="${attr.attributeId}"/>
                                        <input type="hidden" name="role" value="${role}"/>
                                        <input type="hidden" name="expectedSignature" value="${roleSignatureById[attr.attributeId]}"/>
                                        <input type="hidden" name="roleCsrfToken" value="${roleCsrfToken}"/>
                                        <button class="btn btn-sm btn-outline-danger">Gỡ ${role eq 'VARIANT' ? 'biến thể' : 'thông số'}</button>
                                    </form></c:if>
                                </c:forEach>
                            </td>
                        </tr>
                    </c:if>
                </c:forEach>
                <c:if test="${mappedCount eq 0}"><tr><td colspan="6" class="text-center text-muted py-4">Danh mục chưa có thuộc tính.</td></tr></c:if>
                </tbody>
            </table>
        </div></div>
        <p class="text-muted small mt-2">Biến thể dùng để tạo phiên bản/SKU. Thông số kỹ thuật mô tả sản phẩm.</p>
    </c:otherwise></c:choose>
</div></div>
<script>
(function () {
    function picker(root, units) {
        const select = root.querySelector('[data-picker-select]');
        const value = root.querySelector('[data-picker-value]');
        const custom = root.querySelector('[data-picker-custom]');
        if (units) {
            ['', 'GB', 'TB', 'Hz', 'mAh', 'W', 'V', 'mm', 'cm', 'kg', 'g', 'inch', 'MP', 'Mbps'].forEach(function (unit) {
                select.add(new Option(unit || 'Không có', unit));
            });
            select.add(new Option('+ Đơn vị khác', '__custom__'));
        }
        function set(next) {
            next = next || '';
            const found = Array.from(select.options).some(function (o) { return o.value === next && o.value !== '__custom__'; });
            select.value = found ? next : '__custom__';
            custom.value = found ? '' : next;
            sync();
        }
        function sync() {
            const other = select.value === '__custom__';
            custom.hidden = !other;
            custom.required = other;
            value.value = other ? custom.value.trim() : select.value;
        }
        select.addEventListener('change', sync);
        custom.addEventListener('input', sync);
        set(root.dataset.current);
        return {set: set, disable: function (disabled) {
            select.disabled = disabled; custom.disabled = disabled;
        }};
    }
    const groups = new Map();
    document.querySelectorAll('[data-group-picker]').forEach(function (root) { groups.set(root, picker(root, false)); });
    document.querySelectorAll('[data-unit-picker]').forEach(function (root) { picker(root, true); });
    const form = document.getElementById('unifiedAttributeForm');
    if (!form) return;
    const role = form.elements.role, attr = form.elements.attributeId;
    const search = document.getElementById('attributeSearch');
    const fields = document.getElementById('newAttributeFields');
    const info = document.getElementById('attributeInfo');
    const group = groups.get(form.querySelector('[data-group-picker]'));
    const nextOrder = form.elements.displayOrder.value;
    let previous = '';
    function normalize(s) { return (s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D').toLowerCase(); }
    function update() {
        const query = normalize(search.value.trim());
        Array.from(attr.options).forEach(function (option) {
            const type = option.dataset.role;
            option.disabled = !!type && (type === role.value || type === 'BOTH');
            option.hidden = !!option.value && option.value !== '0' && !!query && !normalize(option.textContent).includes(query);
        });
        if (attr.selectedOptions[0] && (attr.selectedOptions[0].disabled || attr.selectedOptions[0].hidden)) attr.value = '';
        const option = attr.selectedOptions[0], isNew = attr.value === '0';
        fields.hidden = !isNew;
        fields.querySelectorAll('input, select').forEach(function (el) { el.disabled = !isNew; });
        form.elements.expectedSignature.value = option && option.dataset.signature || 'NONE';
        const key = attr.value + ':' + role.value;
        if (key !== previous) {
            const mapped = !!(option && option.dataset.role);
            group.set(mapped ? option.dataset.group : (role.value === 'VARIANT' ? 'Biến thể' : 'Thông số kỹ thuật'));
            group.disable(mapped);
            form.elements.displayOrder.value = mapped ? option.dataset.order : nextOrder;
            form.elements.displayOrder.readOnly = mapped;
            form.elements.isRequired.checked = mapped && option.dataset.required === 'true';
            form.elements.isRequired.disabled = mapped;
            previous = key;
        }
        info.hidden = !option || isNew || !attr.value;
        if (!info.hidden) info.textContent = 'Kiểu: ' + (option.dataset.type || '—') + ' · Đơn vị: ' + (option.dataset.unit || 'Không có');
    }
    role.addEventListener('change', update);
    attr.addEventListener('change', update);
    search.addEventListener('input', update);
    update();
}());
</script>
</c:when>
<c:otherwise>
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
                                                          onsubmit="return OECSDialog.confirmSubmit(event, 'Gỡ vai trò này khỏi danh mục? Dữ liệu đã dùng sẽ được bảo vệ.', {title: 'Gỡ vai trò'});">
                                                        <c:if test="${param.unified eq '1'}"><input type="hidden" name="unified" value="1"/></c:if>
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
                                              onsubmit="return confirmAttributeHardDelete(this, event);">
                                            <c:if test="${param.unified eq '1'}"><input type="hidden" name="unified" value="1"/></c:if>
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
function confirmAttributeHardDelete(form, event) {
    return OECSDialog.typedSubmit(event, form, form.dataset.attributeName);
}
</script>

</div>

</div>
</c:otherwise>
</c:choose>
<%@include file="/WEB-INF/include/footer.jsp" %>
