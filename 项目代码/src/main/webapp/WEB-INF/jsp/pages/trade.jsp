<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<section id="trade" data-campus="<c:out value="${tradeUser.campus}"/>" data-user="${tradeUser.userId}"
         data-admin="${role eq 'admin'}" data-swap="${activePage eq 'swap'}">
    <div class="page-heading">
        <h1><c:out value="${pageTitle}"/></h1>
        <c:if test="${role eq 'student'}">
            <p>信用分 ${tradeUser.creditScore} · ${tradeUser.creditScore ge 120 ? '优秀' : tradeUser.creditScore ge 90 ? '良好' : tradeUser.creditScore ge 60 ? '一般' : '受限'}</p>
        </c:if>
    </div>
    <nav class="d-flex gap-2 flex-wrap mb-3" aria-label="流转分类" data-tabs></nav>
    <div data-list class="d-grid gap-3" aria-live="polite">正在加载…</div>
    <template id="trade-places">
        <select class="form-select" aria-label="校内交接地点" required>
            <option value="">选择交接地点</option>
            <c:forEach items="${places}" var="point">
                <option value="<c:out value="${point.value}"/>"><c:out value="${point.label}"/></option>
            </c:forEach>
        </select>
    </template>
</section>
