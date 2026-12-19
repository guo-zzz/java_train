<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${activePage eq 'chat'}">
    <div class="page-heading"><h1>消息中心</h1><p>站内通知和匿名会话都在这里，按需要切换。</p></div>
    <jsp:include page="../fragments/message-tabs.jsp"/>
</c:if>
<section class="panel padded" id="community" data-module="${activePage}" data-student="${role eq 'student'}">
    <c:if test="${activePage ne 'chat'}">
        <div class="community-head">
            <div>
                <span class="community-eyebrow">互助社区</span>
                <h1><c:out value="${pageTitle}"/></h1>
            </div>
            <nav class="hub-switch" aria-label="互助板块">
                <c:choose>
                    <c:when test="${activePage eq 'demand'}"><a href="${ctx}/pages/modules/skill">技能大厅 →</a></c:when>
                    <c:when test="${activePage eq 'skill'}"><a href="${ctx}/pages/modules/demand">求物广场 →</a></c:when>
                </c:choose>
            </nav>
        </div>
    </c:if>
    <nav class="d-flex flex-wrap gap-2 my-3" id="community-nav" aria-label="板块功能"></nav>
    <div id="community-filter"></div>
    <div id="community-list" class="row g-3 mt-1" aria-live="polite"></div>
    <div id="community-pages" class="mt-3 d-flex align-items-center gap-2"></div>
    <dialog class="border-0 rounded-4 shadow p-4" id="community-dialog" aria-labelledby="dialog-heading"></dialog>
    <template id="options">
    <select name="categories"><c:forEach var="entry" items="${categories}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach></select>
    <select name="courses"><c:forEach var="entry" items="${courses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach></select>
    <select name="campuses"><c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach></select>
    </template>
</section>
