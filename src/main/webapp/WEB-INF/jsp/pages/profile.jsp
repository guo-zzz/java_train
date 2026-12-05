<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>个人中心</h1></div>
<section class="panel padded profile-card">
    <div><h2><c:out value="${profile.alias}"/></h2><p><c:out value="${profile.campus}"/><c:if test="${verified}"> <span class="verification">已认证</span></c:if></p></div>
    <div class="profile-credit"><span>信用分</span><strong><c:out value="${profile.creditScore}"/></strong></div>
</section>
<c:if test="${role eq 'student'}">
    <section class="panel padded section-gap">
        <h2>校园身份认证</h2>
        <p role="status" data-verify-status>
            <c:choose>
                <c:when test="${verifyStatus eq 1}">邮箱已通过</c:when>
                <c:when test="${verifyStatus eq 2}">待人工复核</c:when>
                <c:when test="${verifyStatus eq 3}">人工复核通过</c:when>
                <c:when test="${verifyStatus eq 4}">人工复核驳回</c:when>
                <c:otherwise>未认证</c:otherwise>
            </c:choose>
        </p>
        <c:if test="${verifyStatus ne 2 and verifyStatus ne 3}">
            <details data-verify-panel>
                <summary>提交人工复核</summary>
                <form id="verify-form" class="mt-3" method="post" action="${ctx}/api/auth/verify" novalidate>
                    <label for="verify-real-name" class="form-label">真实姓名</label>
                    <input id="verify-real-name" class="form-control" name="realName" required maxlength="50">
                    <label for="verify-student-no" class="form-label mt-2">学号</label>
                    <input id="verify-student-no" class="form-control" name="studentNo" required maxlength="32">
                    <label for="verify-reason" class="form-label mt-2">申请理由</label>
                    <textarea id="verify-reason" class="form-control" name="reason" required maxlength="255"></textarea>
                    <button class="btn btn-primary mt-3" type="submit">提交复核</button>
                </form>
            </details>
        </c:if>
    </section>
</c:if>
<section class="panel padded section-gap" data-profile-items>
    <template data-item-statuses><c:forEach var="label" items="${itemStatuses}"><span><c:out value="${label}"/></span></c:forEach></template>
    <div class="results-bar"><h2>我的物品 <small data-total aria-live="polite">${results.total} 件</small></h2><a class="btn btn-primary" href="${ctx}/pages/publish">发布闲置</a></div>
    <div class="table-responsive" data-profile-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr><th scope="col">物品</th><th scope="col">流转方式</th><th scope="col">状态</th><th scope="col">操作</th></tr></thead>
            <tbody data-profile-rows><c:forEach var="item" items="${results.list}">
                <tr><td><c:out value="${item.title}"/></td><td>${item.tradeMode eq 'consign' ? '低价寄售' : '以物换物'}</td>
                <td><c:out value="${itemStatuses[item.status]}"/></td>
                <td><a href="${ctx}/pages/items/${item.itemId}">查看</a></td></tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-profile-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前页没有物品" scope="request"/><jsp:include page="../fragments/empty.jsp"/>
    </div>
    <c:set var="pagerPath" value="/pages/profile" scope="request"/>
    <c:set var="pagerStatus" value="${itemMyQuery.status}" scope="request"/>
    <jsp:include page="../fragments/pager.jsp"/>
</section>
