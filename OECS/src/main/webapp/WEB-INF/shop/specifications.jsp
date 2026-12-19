<%@page contentType="text/html" pageEncoding="UTF-8"%>
<%@taglib prefix="c" uri="jakarta.tags.core"%>
<style>
.spec-section {max-width:1100px;margin:0 auto 30px;color:#172033}
.spec-section h2,.spec-featured h3 {font-weight:700}
.spec-section h2 {font-size:22px;margin-bottom:16px}
.spec-groups {display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px;align-items:start}
.spec-group {border:1px solid #dfe5ed;border-radius:12px;overflow:hidden;background:#fff;min-width:0}
.spec-group h3 {font-size:16px;font-weight:700;margin:0;padding:13px 16px;background:#eff5ff;color:#234b85}
.spec-group dl,.spec-featured dl {margin:0}
.spec-row {display:grid;grid-template-columns:minmax(0,40%) minmax(0,1fr);gap:12px;padding:10px 14px;border-top:1px solid #e7ebf0}
.spec-row:nth-child(even) {background:#f8fafc}
.spec-row dt {font-weight:500;color:#536176}
.spec-row dd {margin:0;color:#172033;overflow-wrap:anywhere;white-space:pre-line}
.spec-featured {margin:18px 0}
.spec-featured h3 {font-size:17px;margin-bottom:10px}
.spec-featured dl {border:1px solid #e0e7ef;border-radius:10px;overflow:hidden}
.spec-featured .spec-row:first-child,.spec-group .spec-row:first-child {border-top:0}
.spec-featured .spec-row {font-size:13px;padding:8px 12px}
@media(max-width:767px){.spec-groups{grid-template-columns:1fr}.spec-row{grid-template-columns:minmax(0,42%) minmax(0,1fr);gap:8px}}
</style>
<section class="spec-section" id="productSpecifications">
  <h2>Thông số kỹ thuật</h2>
  <div class="spec-groups" id="specGroupsContent">
    <c:forEach items="${specGroups}" var="group">
      <section class="spec-group">
        <h3><c:out value="${group.key}"/></h3>
        <dl>
          <c:forEach items="${group.value}" var="row">
            <div class="spec-row"><dt><c:out value="${row.name}"/></dt><dd><c:out value="${row.value}"/></dd></div>
          </c:forEach>
        </dl>
      </section>
    </c:forEach>
    <c:if test="${empty specGroups}"><p class="text-muted">Chưa có thông số kỹ thuật.</p></c:if>
  </div>
  <div id="baseSpecData" hidden>
    <c:forEach items="${baseSpecRows}" var="row">
      <span class="spec-data-row" data-id="${row.id}" data-order="${row.order}" data-rank="${row.rank}"
            data-name="<c:out value='${row.name}'/>" data-group="<c:out value='${row.group}'/>"
            data-value="<c:out value='${row.value}'/>"></span>
    </c:forEach>
  </div>
</section>
