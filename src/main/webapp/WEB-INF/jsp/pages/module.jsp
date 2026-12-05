<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading">
    <h1><c:out value="${pageTitle}"/></h1>
    <c:if test="${not empty moduleSummary}"><p><c:out value="${moduleSummary}"/></p></c:if>
</div>
<c:choose>
    <c:when test="${activePage eq 'chat'}">
        <div class="chat-layout">
            <section class="panel padded">
                <h2>会话列表</h2>
                <p>暂无会话</p>
            </section>
            <section class="panel">
                <c:set var="emptyTitle" value="请选择会话" scope="request"/>
                <c:set var="emptyHint" value="会话只展示对方代号和认证标记。" scope="request"/>
                <jsp:include page="../fragments/empty.jsp"/>
            </section>
        </div>
    </c:when>
    <c:otherwise><section class="panel"><jsp:include page="../fragments/empty.jsp"/></section></c:otherwise>
</c:choose>
