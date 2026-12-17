<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<section class="panel padded" id="community" data-module="${activePage}" data-student="${role eq 'student'}">
    <h1><c:out value="${pageTitle}"/></h1>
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
