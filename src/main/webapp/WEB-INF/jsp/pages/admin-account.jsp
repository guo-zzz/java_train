<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>账号与认证</h1><p>认证复核与账号启停都在这一页：手机号与邮箱按脱敏规则显示，复核依据是真实姓名与学号。</p></div>
<section class="panel padded" data-account-root>
    <div class="audit-toolbar">
        <a class="btn btn-sm ${userScope eq 'pending' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/account?scope=pending">待复核</a>
        <a class="btn btn-sm ${userScope eq 'all' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/account?scope=all">全部账号</a>
    </div>
    <form class="dashboard-filters mt-3" method="get" action="${ctx}/pages/admin/account">
        <input type="hidden" name="scope" value="${userScope}">
        <div>
            <label class="form-label" for="account-keyword">关键字</label>
            <input class="form-control" id="account-keyword" name="keyword" maxlength="32" placeholder="账号 / 真实姓名 / 学号" value="<c:out value='${userQuery.keyword}'/>">
        </div>
        <div>
            <label class="form-label" for="account-status-filter">账号状态</label>
            <select class="form-select" id="account-status-filter" name="status">
                <option value="">全部</option>
                <option value="1" ${userQuery.status eq 1 ? 'selected' : ''}>正常</option>
                <option value="0" ${userQuery.status eq 0 ? 'selected' : ''}>已停用</option>
            </select>
        </div>
        <div class="audit-toolbar">
            <button class="btn btn-primary" type="submit">查询</button>
        </div>
    </form>
    <p class="form-hint">「待复核」只列出认证状态为待复核的账号；「全部账号」可按关键字与账号状态检索。驳回与停用都必须填写原因，操作会写入审计日志。</p>
    <div class="results-bar mt-3">
        <h2>${userScope eq 'pending' ? '待复核账号' : '账号列表'} <small data-account-total aria-live="polite">${results.total} 条</small></h2>
    </div>
    <div class="table-responsive" data-account-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table account-table align-middle">
            <thead><tr>
                <th scope="col">账号</th><th scope="col">认证资料</th><th scope="col">联系方式</th>
                <th scope="col">校区 / 信用</th><th scope="col">状态</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-account-rows><c:forEach var="row" items="${results.list}">
                <tr data-account-row="${row.userId}">
                    <td>
                        <c:out value="${row.username}"/>
                        <small class="audit-result"><c:out value="${empty row.publicAlias ? '无代号' : row.publicAlias}"/></small>
                    </td>
                    <td>
                        <c:out value="${empty row.realName ? '未填写姓名' : row.realName}"/>
                        <small class="audit-result"><c:out value="${empty row.studentNo ? '无学号' : row.studentNo}"/></small>
                    </td>
                    <td class="account-contact">
                        <c:out value="${empty row.phone ? '无手机号' : row.phone}"/>
                        <small class="audit-result"><c:out value="${empty row.email ? '无邮箱' : row.email}"/></small>
                    </td>
                    <td>
                        <c:choose><c:when test="${empty row.campus}">未设置</c:when><c:otherwise><c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq row.campus}"><c:out value="${entry.label}"/></c:if></c:forEach></c:otherwise></c:choose>
                        <small class="audit-result">信用 <c:out value="${row.creditScore}"/></small>
                    </td>
                    <td class="account-state">
                        <c:choose>
                            <c:when test="${row.verifyStatus eq 3}"><span class="dict-status">已通过</span></c:when>
                            <c:when test="${row.verifyStatus eq 2}"><span class="dict-status is-pending">待复核</span></c:when>
                            <c:when test="${row.verifyStatus eq 4}"><span class="dict-status is-fail">已驳回</span></c:when>
                            <c:when test="${row.verifyStatus eq 1}"><span class="dict-status is-off">邮箱已验证</span></c:when>
                            <c:otherwise><span class="dict-status is-off">未认证</span></c:otherwise>
                        </c:choose>
                        <c:choose>
                            <c:when test="${row.status eq 1}"><span class="dict-status">正常</span></c:when>
                            <c:otherwise><span class="dict-status is-fail">已停用</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td class="account-actions row-actions">
                        <c:if test="${row.verifyStatus eq 2}">
                            <button class="btn btn-link btn-sm" type="button" data-account-pass="${row.userId}" data-account-label="<c:out value='${row.username}'/>">通过</button>
                            <button class="btn btn-link btn-sm text-danger" type="button" data-account-verify-reject="${row.userId}" data-account-label="<c:out value='${row.username}'/>">驳回</button>
                        </c:if>
                        <c:choose>
                            <c:when test="${row.status eq 1}">
                                <button class="btn btn-link btn-sm text-danger" type="button" data-account-status="0" data-account-user="${row.userId}" data-account-label="<c:out value='${row.username}'/>">停用</button>
                            </c:when>
                            <c:otherwise>
                                <button class="btn btn-link btn-sm" type="button" data-account-status="1" data-account-user="${row.userId}" data-account-label="<c:out value='${row.username}'/>">启用</button>
                            </c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-account-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="${userScope eq 'pending' ? '当前没有待复核账号' : '没有匹配的账号'}" scope="request"/>
        <c:set var="emptyHint" value="学生提交校园认证后会出现在待复核列表。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
    <nav aria-label="分页" class="page-controls" data-pager>
        <c:if test="${results.pages gt 0}">
            <c:url var="previousUrl" value="/pages/admin/account">
                <c:param name="scope" value="${userScope}"/>
                <c:param name="page" value="${results.page gt results.pages ? results.pages : results.page - 1}"/>
                <c:param name="pageSize" value="${results.pageSize}"/>
                <c:param name="keyword" value="${userQuery.keyword}"/>
                <c:param name="status" value="${userQuery.status}"/>
            </c:url>
            <c:url var="nextUrl" value="/pages/admin/account">
                <c:param name="scope" value="${userScope}"/>
                <c:param name="page" value="${results.page + 1}"/>
                <c:param name="pageSize" value="${results.pageSize}"/>
                <c:param name="keyword" value="${userQuery.keyword}"/>
                <c:param name="status" value="${userQuery.status}"/>
            </c:url>
            <c:if test="${results.page gt 1}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${previousUrl}"/>" data-page="${results.page gt results.pages ? results.pages : results.page - 1}">上一页</a></c:if>
            <span>第 ${results.page} / ${results.pages} 页</span>
            <c:if test="${results.page lt results.pages}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${nextUrl}"/>" data-page="${results.page + 1}">下一页</a></c:if>
        </c:if>
    </nav>
</section>
<form class="panel padded section-gap" data-account-reason hidden novalidate>
    <h2 data-account-reason-title>填写原因</h2>
    <p class="form-hint" data-account-scope></p>
    <label class="form-label" for="account-remark">原因</label>
    <textarea class="form-control" id="account-remark" name="remark" rows="2" maxlength="255" required></textarea>
    <div class="invalid-feedback">请填写 1 至 255 字的原因。</div>
    <div class="audit-toolbar mt-3">
        <button class="btn btn-danger btn-sm" type="submit">确认提交</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-account-cancel>取消</button>
    </div>
</form>
