<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<%@taglib prefix="fn" uri="jakarta.tags.functions"%>
<%@taglib prefix="fmt" uri="jakarta.tags.fmt"%>
<%@include file="/WEB-INF/include/header.jsp"%>

<c:url var="listUrl" value="/admin/audit-log"/>
<fmt:setLocale value="vi_VN"/>

<div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
    <div>
        <h3 class="fw-bold text-dark mb-1">Nhật ký hoạt động</h3>
        <p class="text-muted mb-0">Tra cứu thời gian, tài khoản và các thao tác đã được ghi nhận trong hệ thống.</p>
    </div>
    <span class="text-muted small text-nowrap">
        <i class="bi bi-sort-down me-1" aria-hidden="true"></i>Mới nhất trước
    </span>
</div>

<c:choose>
    <c:when test="${not empty auditError}">
        <div class="alert alert-danger d-flex justify-content-between align-items-center gap-3" role="alert">
            <span><i class="bi bi-exclamation-triangle me-2" aria-hidden="true"></i><c:out value="${auditError}"/></span>
            <a href="<c:out value='${listUrl}'/>" class="btn btn-outline-danger btn-sm text-nowrap">Thử lại</a>
        </div>
    </c:when>
    <c:otherwise>
        <div class="row g-3 mb-4">
            <div class="col-12 col-md-4">
                <div class="stat-card h-100">
                    <div class="d-flex justify-content-between align-items-center">
                        <span class="text-muted fs-7 fw-medium">Tổng nhật ký</span>
                        <span class="badge bg-primary-subtle text-primary rounded-pill">
                            <i class="bi bi-journal-text" aria-hidden="true"></i>
                        </span>
                    </div>
                    <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                        <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${totalLogs}" pattern="#,##0"/></span>
                        <span class="text-muted fs-7">Bản ghi trong hệ thống</span>
                    </div>
                </div>
            </div>

            <div class="col-12 col-md-4">
                <div class="stat-card h-100">
                    <div class="d-flex justify-content-between align-items-center">
                        <span class="text-muted fs-7 fw-medium">Hoạt động hôm nay</span>
                        <span class="badge bg-success-subtle text-success rounded-pill">
                            <i class="bi bi-clock-history" aria-hidden="true"></i>
                        </span>
                    </div>
                    <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                        <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${todayLogs}" pattern="#,##0"/></span>
                        <span class="text-success fs-7">Bản ghi hôm nay</span>
                    </div>
                </div>
            </div>

            <div class="col-12 col-md-4">
                <div class="stat-card h-100">
                    <div class="d-flex justify-content-between align-items-center">
                        <span class="text-muted fs-7 fw-medium">Kết quả tra cứu</span>
                        <span class="badge bg-info-subtle text-info rounded-pill">
                            <i class="bi bi-funnel" aria-hidden="true"></i>
                        </span>
                    </div>
                    <div class="mt-2 d-flex align-items-baseline flex-wrap gap-2">
                        <span class="fs-3 fw-bold text-dark"><fmt:formatNumber value="${filteredLogs}" pattern="#,##0"/></span>
                        <span class="text-muted fs-7">Bản ghi phù hợp bộ lọc</span>
                    </div>
                </div>
            </div>
        </div>

        <section class="card-custom overflow-hidden" aria-label="Danh sách nhật ký hoạt động">
            <div class="p-3 border-bottom">
                <form method="get" action="<c:out value='${listUrl}'/>" class="row g-3 align-items-end">
                    <div class="col-12 col-xl-5">
                        <label for="auditKeyword" class="form-label small fw-semibold">Tìm kiếm</label>
                        <div class="input-group">
                            <span class="input-group-text bg-light"><i class="bi bi-search" aria-hidden="true"></i></span>
                            <input id="auditKeyword" name="keyword" type="search" maxlength="150"
                                   value="<c:out value='${keyword}'/>" class="form-control"
                                   placeholder="Tài khoản, mã, nội dung, IP...">
                        </div>
                    </div>
                    <div class="col-6 col-xl-3">
                        <label for="auditAction" class="form-label small fw-semibold">Hành động</label>
                        <select id="auditAction" name="action" class="form-select">
                            <option value="">Tất cả hành động</option>
                            <c:forEach var="action" items="${availableActions}">
                                <option value="<c:out value='${action}'/>" ${selectedAction eq action ? 'selected' : ''}>
                                    <c:out value="${action}"/>
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="col-6 col-xl-2">
                        <label for="auditEntityType" class="form-label small fw-semibold">Đối tượng</label>
                        <select id="auditEntityType" name="entityType" class="form-select">
                            <option value="">Tất cả đối tượng</option>
                            <c:forEach var="entityType" items="${availableEntityTypes}">
                                <option value="<c:out value='${entityType}'/>" ${selectedEntityType eq entityType ? 'selected' : ''}>
                                    <c:out value="${entityType}"/>
                                </option>
                            </c:forEach>
                        </select>
                    </div>
                    <div class="col-12 col-xl-2 d-flex gap-2">
                        <button type="submit" class="btn btn-primary flex-fill text-nowrap">
                            <i class="bi bi-funnel me-1" aria-hidden="true"></i>Lọc
                        </button>
                        <a href="<c:out value='${listUrl}'/>" class="btn btn-outline-secondary"
                           title="Xóa bộ lọc" aria-label="Xóa bộ lọc">
                            <i class="bi bi-arrow-counterclockwise" aria-hidden="true"></i>
                        </a>
                    </div>
                </form>
            </div>

            <div class="table-responsive">
                <table class="table table-custom align-middle mb-0">
                    <thead>
                        <tr>
                            <th scope="col" class="text-nowrap">MÃ LOG</th>
                            <th scope="col" class="text-nowrap">THỜI GIAN</th>
                            <th scope="col">NGƯỜI THỰC HIỆN</th>
                            <th scope="col">HÀNH ĐỘNG</th>
                            <th scope="col">ĐỐI TƯỢNG</th>
                            <th scope="col">MÔ TẢ</th>
                            <th scope="col" class="text-nowrap">ĐỊA CHỈ IP</th>
                        </tr>
                    </thead>
                    <tbody>
                        <c:forEach var="log" items="${auditLogs}">
                            <tr>
                                <td class="text-nowrap">
                                    <span class="text-muted fw-semibold">#<c:out value="${log.logId}"/></span>
                                </td>
                                <td class="text-nowrap">
                                    <div class="text-dark fw-medium"><fmt:formatDate value="${log.createdAt}" pattern="dd/MM/yyyy"/></div>
                                    <span class="small text-muted"><fmt:formatDate value="${log.createdAt}" pattern="HH:mm:ss"/></span>
                                </td>
                                <td style="min-width: 170px;">
                                    <c:choose>
                                        <c:when test="${not empty log.actorIdentifier}">
                                            <div class="fw-semibold text-dark text-break"><c:out value="${log.actorIdentifier}"/></div>
                                        </c:when>
                                        <c:when test="${not empty log.actorUserId}">
                                            <div class="fw-semibold text-dark">Tài khoản #<c:out value="${log.actorUserId}"/></div>
                                        </c:when>
                                        <c:otherwise><span class="text-muted">Không xác định</span></c:otherwise>
                                    </c:choose>
                                    <c:if test="${not empty log.actorIdentifier and not empty log.actorUserId}">
                                        <span class="small text-muted">Account #<c:out value="${log.actorUserId}"/></span>
                                    </c:if>
                                </td>
                                <td style="min-width: 150px;">
                                    <c:choose>
                                        <c:when test="${fn:contains(log.action, 'FAILED') or fn:startsWith(log.action, 'DELETE_') or fn:startsWith(log.action, 'HARD_DELETE_') or fn:startsWith(log.action, 'LOCK_')}">
                                            <c:set var="badgeClass" value="bg-danger-subtle text-danger"/>
                                        </c:when>
                                        <c:when test="${fn:startsWith(log.action, 'CREATE_')}">
                                            <c:set var="badgeClass" value="bg-primary-subtle text-primary"/>
                                        </c:when>
                                        <c:when test="${fn:startsWith(log.action, 'UPDATE_') or fn:startsWith(log.action, 'CHANGE_') or fn:startsWith(log.action, 'RESET_')}">
                                            <c:set var="badgeClass" value="bg-warning-subtle text-warning-emphasis"/>
                                        </c:when>
                                        <c:when test="${fn:contains(log.action, 'SUCCESS') or fn:startsWith(log.action, 'UNLOCK_') or fn:startsWith(log.action, 'REACTIVATE_') or fn:startsWith(log.action, 'RESTORE_')}">
                                            <c:set var="badgeClass" value="bg-success-subtle text-success"/>
                                        </c:when>
                                        <c:otherwise><c:set var="badgeClass" value="bg-secondary-subtle text-secondary"/></c:otherwise>
                                    </c:choose>
                                    <span class="badge ${badgeClass} text-wrap text-break text-start">
                                        <c:out value="${log.action}"/>
                                    </span>
                                </td>
                                <td>
                                    <span class="badge bg-info-subtle text-info text-wrap text-break text-start"><c:out value="${log.entityType}"/></span>
                                    <c:if test="${not empty log.entityId}">
                                        <div class="small text-muted mt-1">#<c:out value="${log.entityId}"/></div>
                                    </c:if>
                                </td>
                                <td style="min-width: 200px; max-width: 400px;">
                                    <span class="text-break text-muted"><c:out value="${empty log.description ? '-' : log.description}"/></span>
                                </td>
                                <td style="min-width: 105px;">
                                    <span class="small text-muted text-break"><c:out value="${empty log.ipAddress ? '-' : log.ipAddress}"/></span>
                                </td>
                            </tr>
                        </c:forEach>
                        <c:if test="${empty auditLogs}">
                            <tr>
                                <td colspan="7" class="text-center py-5">
                                    <i class="bi bi-journal-x fs-2 text-secondary" aria-hidden="true"></i>
                                    <p class="fw-medium mt-2 mb-1">Không tìm thấy nhật ký</p>
                                    <span class="small text-muted">
                                        ${totalLogs eq 0 ? 'Chưa có hoạt động nào được ghi nhận.' : 'Hãy thử thay đổi bộ lọc hoặc từ khóa.'}
                                    </span>
                                </td>
                            </tr>
                        </c:if>
                    </tbody>
                </table>
            </div>

            <div class="p-3 border-top d-flex justify-content-between align-items-center gap-3 flex-wrap">
                <span class="small text-muted">
                    <c:choose>
                        <c:when test="${not empty auditLogs}">
                            Hiển thị <strong class="text-dark"><fmt:formatNumber value="${(currentPage - 1) * pageSize + 1}"/>–<fmt:formatNumber value="${(currentPage - 1) * pageSize + fn:length(auditLogs)}"/></strong>
                            / <fmt:formatNumber value="${filteredLogs}"/> bản ghi
                        </c:when>
                        <c:otherwise>0 bản ghi</c:otherwise>
                    </c:choose>
                </span>
                <nav class="d-flex align-items-center gap-2" aria-label="Phân trang nhật ký">
                    <c:choose>
                        <c:when test="${currentPage gt 1}">
                            <c:url var="previousUrl" value="/admin/audit-log">
                                <c:param name="keyword" value="${keyword}"/>
                                <c:param name="action" value="${selectedAction}"/>
                                <c:param name="entityType" value="${selectedEntityType}"/>
                                <c:param name="page" value="${currentPage - 1}"/>
                            </c:url>
                            <a href="<c:out value='${previousUrl}'/>" class="btn btn-outline-secondary btn-sm text-nowrap" rel="prev">
                                <i class="bi bi-chevron-left" aria-hidden="true"></i> Trước
                            </a>
                        </c:when>
                        <c:otherwise><button type="button" class="btn btn-outline-secondary btn-sm text-nowrap" disabled><i class="bi bi-chevron-left" aria-hidden="true"></i> Trước</button></c:otherwise>
                    </c:choose>
                    <span class="small text-muted text-nowrap">Trang <strong class="text-dark"><fmt:formatNumber value="${currentPage}"/></strong> / <fmt:formatNumber value="${totalPages}"/></span>
                    <c:choose>
                        <c:when test="${currentPage lt totalPages}">
                            <c:url var="nextUrl" value="/admin/audit-log">
                                <c:param name="keyword" value="${keyword}"/>
                                <c:param name="action" value="${selectedAction}"/>
                                <c:param name="entityType" value="${selectedEntityType}"/>
                                <c:param name="page" value="${currentPage + 1}"/>
                            </c:url>
                            <a href="<c:out value='${nextUrl}'/>" class="btn btn-outline-secondary btn-sm text-nowrap" rel="next">
                                Sau <i class="bi bi-chevron-right" aria-hidden="true"></i>
                            </a>
                        </c:when>
                        <c:otherwise><button type="button" class="btn btn-outline-secondary btn-sm text-nowrap" disabled>Sau <i class="bi bi-chevron-right" aria-hidden="true"></i></button></c:otherwise>
                    </c:choose>
                </nav>
            </div>
        </section>
    </c:otherwise>
</c:choose>

<%@include file="/WEB-INF/include/footer.jsp"%>
