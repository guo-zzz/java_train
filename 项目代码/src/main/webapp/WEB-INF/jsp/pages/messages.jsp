<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>消息中心</h1><p>站内通知和匿名会话都在这里，按需要切换。</p></div>
<jsp:include page="../fragments/message-tabs.jsp"/>
<section class="panel padded" data-messages data-page="${results.page}" data-page-size="${results.pageSize}">
    <form class="results-bar" id="messages-filter" method="get" action="${ctx}/pages/messages">
        <h2>站内通知 <small data-total aria-live="polite">${results.total} 条</small></h2>
        <button class="btn btn-outline-primary btn-sm" type="button" data-read-all>全部标为已读</button>
    </form>
    <div class="table-responsive" data-message-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr><th scope="col">通知</th><th scope="col">状态</th><th scope="col">操作</th></tr></thead>
            <tbody data-message-rows>
                <c:forEach var="notice" items="${results.list}">
                    <tr><td><strong><c:out value="${notice.title}"/></strong><p class="notification-content"><c:out value="${notice.content}"/></p></td>
                    <td>${notice.isRead ? '已读' : '未读'}</td><td>
                    <c:if test="${not notice.isRead}"><button class="btn btn-link btn-sm" type="button" data-read="${notice.notifyId}">标为已读</button></c:if></td></tr>
                </c:forEach>
            </tbody>
        </table>
    </div>
    <div data-message-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前页没有站内通知" scope="request"/><jsp:include page="../fragments/empty.jsp"/>
    </div>
    <c:set var="pagerPath" value="/pages/messages" scope="request"/>
    <c:set var="pagerNotifyType" value="${notifyQuery.notifyType}" scope="request"/><jsp:include page="../fragments/pager.jsp"/>
</section>
