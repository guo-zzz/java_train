<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<nav aria-label="分页" class="page-controls" data-pager>
    <c:if test="${results.pages gt 0}">
        <c:url var="previousUrl" value="${pagerPath}">
            <c:param name="page" value="${results.page gt results.pages ? results.pages : results.page - 1}"/>
            <c:param name="pageSize" value="${results.pageSize}"/>
            <%@ include file="pager-filters.jspf" %>
        </c:url>
        <c:url var="nextUrl" value="${pagerPath}">
            <c:param name="page" value="${results.page + 1}"/>
            <c:param name="pageSize" value="${results.pageSize}"/>
            <%@ include file="pager-filters.jspf" %>
        </c:url>
        <c:if test="${results.page gt 1}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${previousUrl}"/>" data-page="${results.page gt results.pages ? results.pages : results.page - 1}">上一页</a></c:if>
        <span>第 ${results.page} / ${results.pages} 页</span>
        <c:if test="${results.page lt results.pages}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${nextUrl}"/>" data-page="${results.page + 1}">下一页</a></c:if>
    </c:if>
</nav>
