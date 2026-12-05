<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="empty-state" data-empty-state>
    <span class="empty-shape" aria-hidden="true"></span>
    <h2><c:out value="${emptyTitle}"/></h2>
    <c:if test="${not empty emptyHint}"><p><c:out value="${emptyHint}"/></p></c:if>
</div>
