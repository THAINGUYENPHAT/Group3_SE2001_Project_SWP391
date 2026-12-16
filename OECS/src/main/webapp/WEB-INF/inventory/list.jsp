<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>

<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="prevPageUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber - 1}"/>
</c:url>

<c:url var="nextPageUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber + 1}"/>
</c:url>

<c:url var="stockListUrl" value="/inventory">
    <c:param name="keyword" value="${keyword}"/>
    <c:param name="status" value="${status}"/>
    <c:param name="page" value="${pageNumber}"/>
</c:url>

<div class="d-flex flex-column flex-md-row justify-content-between align-items-start align-items-md-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">Quản lý tồn kho</h3>
        <p class="text-muted fs-7 mb-0">
            ${canAdjustStock ? 'Nhập kho, xuất kho, kiểm kê và xem lịch sử biến động tồn kho.' : 'Xem tồn kho và lịch sử biến động theo từng phiên bản.'}
        </p>
    </div>
    <a href="#stockHistory" class="btn btn-light border rounded-3 fw-semibold px-3 py-2">
        <i class="bi bi-clock-history me-1" aria-hidden="true"></i> Lịch sử kho
    </a>
</div>

<c:if test="${not empty sessionScope.inventorySuccess}">
    <div class="alert alert-success" role="status">
        <c:out value="${sessionScope.inventorySuccess}"/>
    </div>
    <c:remove var="inventorySuccess" scope="session"/>
</c:if>

<c:if test="${not empty sessionScope.inventoryError}">
    <div class="alert alert-danger" role="alert">
        <c:out value="${sessionScope.inventoryError}"/>
    </div>
    <c:remove var="inventoryError" scope="session"/>
</c:if>

<section class="card-custom overflow-hidden mb-4" aria-label="Danh sách tồn kho">
    <div class="p-3 border-bottom">
        <form method="GET" action="${pageContext.request.contextPath}/inventory"
              class="row g-2 align-items-end mb-0">
            <div class="col-12 col-md">
                <label for="inventoryKeyword" class="form-label fw-semibold fs-7 mb-1">Tìm sản phẩm hoặc SKU</label>
                <div class="position-relative">
                    <i class="bi bi-search position-absolute top-50 start-0 translate-middle-y ms-3 text-muted" aria-hidden="true"></i>
                    <input type="search" id="inventoryKeyword" class="form-control ps-5"
                           name="keyword" maxlength="100" placeholder="Tên sản phẩm hoặc mã SKU"
                           value="${fn:escapeXml(keyword)}">
                </div>
            </div>
            <div class="col-12 col-sm col-md-3">
                <label for="inventoryStatus" class="form-label fw-semibold fs-7 mb-1">Trạng thái kho</label>
                <select id="inventoryStatus" class="form-select" name="status">
                    <option value="ALL" ${status eq 'ALL' ? 'selected' : ''}>Tất cả</option>
                    <option value="LOW" ${status eq 'LOW' ? 'selected' : ''}>Sắp hết (1–5)</option>
                    <option value="OUT" ${status eq 'OUT' ? 'selected' : ''}>Hết hàng (0)</option>
                </select>
            </div>
            <div class="col-auto">
                <button type="submit" class="btn btn-primary">Tìm kiếm</button>
                <c:if test="${not empty keyword or (not empty status and status ne 'ALL')}">
                    <a class="btn btn-light border" href="${pageContext.request.contextPath}/inventory"
                       title="Đặt lại bộ lọc" aria-label="Đặt lại bộ lọc">
                        <i class="bi bi-x-lg" aria-hidden="true"></i>
                    </a>
                </c:if>
            </div>
        </form>
    </div>

    <div class="table-responsive">
        <table class="table table-custom align-middle mb-0">
            <thead>
                <tr>
                    <th scope="col" style="min-width: 220px;">SẢN PHẨM / PHIÊN BẢN</th>
                    <th scope="col" class="text-end text-nowrap">TỒN THỰC TẾ</th>
                    <th scope="col" class="text-end text-nowrap">GIỮ CHỖ</th>
                    <th scope="col" class="text-end text-nowrap">KHẢ DỤNG</th>
                    <th scope="col" class="text-nowrap">TRẠNG THÁI</th>
                    <c:if test="${canAdjustStock}">
                        <th scope="col" style="min-width: 270px;">NHẬP / XUẤT / KIỂM KÊ</th>
                    </c:if>
                    <th scope="col" class="text-end text-nowrap">THAO TÁC</th>
                </tr>
            </thead>
            <tbody>
                <c:choose>
                    <c:when test="${not empty items}">
                        <c:forEach items="${items}" var="item">
                            <tr>
                                <td>
                                    <div class="fw-bold text-dark"><c:out value="${item.productName}"/></div>
                                    <div class="small text-muted" style="max-width: 340px; overflow-wrap: anywhere;">
                                        <c:out value="${item.variantLabel}"/>
                                    </div>
                                    <small class="text-muted">Variant #${item.variantId}</small>
                                </td>
                                <td class="text-end">
                                    <strong class="text-dark">
                                        <fmt:formatNumber value="${item.stockQuantity}" pattern="#,##0"/>
                                    </strong>
                                </td>
                                <td class="text-end">
                                    <span class="fw-semibold ${item.reservedQuantity gt 0 ? 'text-warning-emphasis' : 'text-muted'}">
                                        <fmt:formatNumber value="${item.reservedQuantity}" pattern="#,##0"/>
                                    </span>
                                </td>
                                <td class="text-end">
                                    <strong class="${item.availableQuantity eq 0 ? 'text-danger' : 'text-success'}">
                                        <fmt:formatNumber value="${item.availableQuantity}" pattern="#,##0"/>
                                    </strong>
                                </td>
                                <td class="text-nowrap">
                                    <c:choose>
                                        <c:when test="${not item.editable}">
                                            <span class="badge rounded-pill bg-secondary-subtle text-secondary border border-secondary-subtle">
                                                Ngừng kinh doanh
                                            </span>
                                        </c:when>
                                        <c:when test="${item.availableQuantity eq 0}">
                                            <span class="badge rounded-pill bg-danger-subtle text-danger border border-danger-subtle">
                                                Hết hàng
                                            </span>
                                        </c:when>
                                        <c:when test="${item.availableQuantity le 5}">
                                            <span class="badge rounded-pill bg-warning-subtle text-warning-emphasis border border-warning-subtle">
                                                Sắp hết
                                            </span>
                                        </c:when>
                                        <c:otherwise>
                                            <span class="badge rounded-pill bg-success-subtle text-success border border-success-subtle">
                                                Còn hàng
                                            </span>
                                        </c:otherwise>
                                    </c:choose>
                                </td>
                                <c:if test="${canAdjustStock}">
                                    <td>
                                        <c:choose>
                                            <c:when test="${item.editable and sessionScope.loggedInUser.admin}">
                                                <form method="POST" action="${fn:escapeXml(stockListUrl)}" class="mb-0">
                                                    <input type="hidden" name="csrfToken" value="${fn:escapeXml(csrfToken)}">
                                                    <input type="hidden" name="variantId" value="${item.variantId}">
                                                    <input type="hidden" name="stockVersion" value="${item.stockVersion}">
                                                    <div class="d-flex gap-2 mb-2">
                                                        <select name="action" class="form-select form-select-sm"
                                                                aria-label="Thao tác tồn kho" required>
                                                            <option value="IN">Nhập thêm</option>
                                                            <option value="OUT">Xuất kho</option>
                                                            <option value="SET">Kiểm kê</option>
                                                        </select>
                                                        <input name="quantity" type="number" class="form-control form-control-sm"
                                                               style="width: 90px; flex-shrink: 0;"
                                                               min="0" max="2147483647" step="1" value="1"
                                                               aria-label="Số lượng" required>
                                                    </div>
                                                    <div class="d-flex gap-2">
                                                        <input name="note" type="text" class="form-control form-control-sm"
                                                               maxlength="500" placeholder="Nhập lý do" aria-label="Lý do" required>
                                                        <button type="submit" class="btn btn-sm btn-primary">Lưu</button>
                                                    </div>
                                                </form>
                                                <small class="text-muted d-block mt-1">Kiểm kê = đặt lại số tồn thực tế.</small>
                                            </c:when>
                                            <c:otherwise>
                                                <small class="text-muted">
                                                    ${sessionScope.loggedInUser.admin ? 'Không thể chỉnh khi ngừng bán.' : 'Chỉ xem — liên hệ Admin để điều chỉnh.'}
                                                </small>
                                            </c:otherwise>
                                        </c:choose>
                                    </td>
                                </c:if>
                                <td class="text-end text-nowrap">
                                    <div class="d-inline-flex gap-1">
                                        <a class="btn btn-sm btn-light text-primary border rounded-2"
                                           href="${pageContext.request.contextPath}/product-sku?productId=${item.productId}"
                                           title="Xem quản lý SKU">
                                            <i class="bi bi-upc me-1" aria-hidden="true"></i>SKU
                                        </a>
                                        <a class="btn btn-sm btn-light text-secondary border rounded-2"
                                           href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${item.variantId}#stockHistory"
                                           title="Xem lịch sử kho">
                                            <i class="bi bi-clock-history me-1" aria-hidden="true"></i>Lịch sử
                                        </a>
                                    </div>
                                </td>
                            </tr>
                        </c:forEach>
                    </c:when>
                    <c:otherwise>
                        <tr>
                            <td colspan="${canAdjustStock ? 7 : 6}" class="text-center py-5">
                                <i class="bi bi-box-seam fs-1 text-secondary" aria-hidden="true"></i>
                                <p class="fw-medium mt-2 mb-0">Không tìm thấy phiên bản phù hợp.</p>
                            </td>
                        </tr>
                    </c:otherwise>
                </c:choose>
            </tbody>
        </table>
    </div>

    <div class="p-3 border-top bg-white d-flex justify-content-between align-items-center flex-wrap gap-2">
        <span class="text-muted fs-7">
            Tìm thấy <strong><fmt:formatNumber value="${totalItems}" pattern="#,##0"/></strong> phiên bản
        </span>
        <nav class="d-flex align-items-center gap-2" aria-label="Trang danh sách tồn kho">
            <c:if test="${pageNumber gt 1}">
                <a class="btn btn-sm btn-light border" href="${fn:escapeXml(prevPageUrl)}">
                    <i class="bi bi-chevron-left" aria-hidden="true"></i> Trang trước
                </a>
            </c:if>
            <span class="text-muted small">Trang ${pageNumber} / ${totalPages}</span>
            <c:if test="${pageNumber lt totalPages}">
                <a class="btn btn-sm btn-light border" href="${fn:escapeXml(nextPageUrl)}">
                    Trang sau <i class="bi bi-chevron-right" aria-hidden="true"></i>
                </a>
            </c:if>
        </nav>
    </div>
</section>

<section class="card-custom overflow-hidden" id="stockHistory" style="scroll-margin-top: 6rem;">
    <div class="p-3 border-bottom d-flex justify-content-between align-items-center flex-wrap gap-2">
        <div>
            <c:choose>
                <c:when test="${not empty historyVariantId}">
                    <h2 class="h5 fw-bold text-dark mb-1">Lịch sử kho · Variant #${historyVariantId}</h2>
                    <p class="text-muted small mb-0"><c:out value="${historyProduct}"/></p>
                </c:when>
                <c:otherwise>
                    <h2 class="h5 fw-bold text-dark mb-0">Lịch sử biến động kho gần đây</h2>
                </c:otherwise>
            </c:choose>
        </div>
        <c:if test="${not empty historyVariantId or historyUnavailable or historyFailed}">
            <a class="btn btn-sm btn-light border" href="${fn:escapeXml(stockListUrl)}">
                <i class="bi bi-arrow-left me-1" aria-hidden="true"></i> Trở về danh sách tồn kho
            </a>
        </c:if>
    </div>

    <c:choose>
        <c:when test="${historyFailed}">
            <div class="alert alert-danger m-3" role="alert">
                Không thể tải lịch sử kho. Vui lòng tải lại trang để thử lại.
            </div>
        </c:when>
        <c:when test="${historyUnavailable}">
            <div class="alert alert-warning m-3" role="alert">
                Phiên bản không tồn tại. Vui lòng chọn lại trong danh sách.
            </div>
        </c:when>
        <c:otherwise>
            <div class="table-responsive">
                <table class="table table-custom align-middle mb-0">
                    <thead>
                        <tr>
                            <th scope="col" class="text-nowrap">THỜI GIAN</th>
                            <th scope="col">PHIÊN BẢN</th>
                            <th scope="col" class="text-nowrap">LOẠI</th>
                            <th scope="col" class="text-end text-nowrap">THAY ĐỔI</th>
                            <th scope="col" class="text-end text-nowrap">TRƯỚC → SAU</th>
                            <th scope="col">NHÂN VIÊN</th>
                            <th scope="col">GHI CHÚ</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:choose>
                            <c:when test="${not empty movements}">
                                <c:forEach items="${movements}" var="m">
                                    <tr>
                                        <td class="text-nowrap">
                                            <fmt:formatDate value="${m.createdAt}" pattern="dd/MM/yyyy HH:mm:ss"/>
                                        </td>
                                        <td>
                                            <strong class="text-dark">Variant #${m.variantId}</strong>
                                            <div class="small text-muted"><c:out value="${m.productName}"/></div>
                                        </td>
                                        <td class="text-nowrap">
                                            <c:choose>
                                                <c:when test="${m.movementType eq 'IN'}">
                                                    <span class="badge rounded-pill bg-success-subtle text-success border border-success-subtle">Nhập kho</span>
                                                </c:when>
                                                <c:when test="${m.movementType eq 'OUT'}">
                                                    <span class="badge rounded-pill bg-danger-subtle text-danger border border-danger-subtle">Xuất kho</span>
                                                </c:when>
                                                <c:when test="${m.movementType eq 'SET'}">
                                                    <span class="badge rounded-pill bg-primary-subtle text-primary border border-primary-subtle">Kiểm kê</span>
                                                </c:when>
                                                <c:when test="${m.movementType eq 'OPENING'}">
                                                    <span class="badge rounded-pill bg-info-subtle text-info-emphasis border border-info-subtle">Số dư đầu</span>
                                                </c:when>
                                                <c:otherwise>
                                                    <span class="badge rounded-pill bg-secondary-subtle text-secondary border border-secondary-subtle">Hệ thống</span>
                                                </c:otherwise>
                                            </c:choose>
                                        </td>
                                        <td class="text-end">
                                            <span class="fw-semibold ${m.quantityDelta ge 0 ? 'text-success' : 'text-danger'}">
                                                <c:if test="${m.quantityDelta gt 0}">+</c:if><c:out value="${m.quantityDelta}"/>
                                            </span>
                                        </td>
                                        <td class="text-end text-nowrap">
                                            ${m.quantityBefore} → ${m.quantityAfter}
                                        </td>
                                        <td><c:out value="${m.actorName}" default="Không ghi nhận"/></td>
                                        <td style="max-width: 280px; overflow-wrap: anywhere;">
                                            <c:out value="${m.note}"/>
                                        </td>
                                    </tr>
                                </c:forEach>
                            </c:when>
                            <c:otherwise>
                                <tr>
                                    <td colspan="7" class="text-center py-4 text-muted">
                                        ${historyPage gt 1 ? 'Không còn biến động trên trang này.' : 'Chưa có lịch sử biến động tồn kho.'}
                                    </td>
                                </tr>
                            </c:otherwise>
                        </c:choose>
                    </tbody>
                </table>
            </div>

            <c:if test="${not empty historyVariantId and (historyPage gt 1 or moreHistory)}">
                <nav class="p-3 border-top bg-white d-flex align-items-center justify-content-end flex-wrap gap-2"
                     aria-label="Trang lịch sử kho">
                    <c:if test="${historyPage gt 1}">
                        <a class="btn btn-sm btn-light border"
                           href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${historyVariantId}&amp;historyPage=${historyPage - 1}#stockHistory">
                            <i class="bi bi-chevron-left" aria-hidden="true"></i> Trang trước
                        </a>
                    </c:if>
                    <span class="text-muted small">Trang ${historyPage}</span>
                    <c:if test="${moreHistory}">
                        <a class="btn btn-sm btn-light border"
                           href="${fn:escapeXml(stockListUrl)}&amp;historyVariantId=${historyVariantId}&amp;historyPage=${historyPage + 1}#stockHistory">
                            Trang sau <i class="bi bi-chevron-right" aria-hidden="true"></i>
                        </a>
                    </c:if>
                </nav>
            </c:if>
        </c:otherwise>
    </c:choose>
</section>

<%@include file="/WEB-INF/include/footer.jsp"%>
