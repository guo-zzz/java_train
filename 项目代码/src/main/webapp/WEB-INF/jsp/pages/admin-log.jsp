<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>操作日志</h1><p>审计只读，不提供修改与删除入口。摘要按约定脱敏，可按操作人、操作码、业务类型与时间区间检索。</p></div>
<section class="panel padded" data-log-root>
    <form id="log-form" class="dashboard-filters log-filters" method="get" action="${ctx}/pages/admin/log">
        <div>
            <label class="form-label" for="log-operation">操作码</label>
            <input class="form-control" id="log-operation" name="operation" maxlength="64" placeholder="例如 report.handle" value="<c:out value='${logQuery.operation}'/>">
        </div>
        <div>
            <label class="form-label" for="log-biz">业务类型</label>
            <input class="form-control" id="log-biz" name="bizType" maxlength="32" placeholder="例如 item / user" value="<c:out value='${logQuery.bizType}'/>">
        </div>
        <div>
            <label class="form-label" for="log-operator">操作人 ID</label>
            <input class="form-control" id="log-operator" name="operatorId" type="number" min="1" step="1" value="<c:out value='${logQuery.operatorId}'/>">
        </div>
        <div class="log-time-field">
            <label class="form-label" for="log-from-local">开始时间</label>
            <input class="form-control" id="log-from-local" type="datetime-local" step="1" data-log-local="from" value="<c:out value='${fn:replace(logFrom, " ", "T")}'/>">
        </div>
        <div class="log-time-field">
            <label class="form-label" for="log-to-local">结束时间</label>
            <input class="form-control" id="log-to-local" type="datetime-local" step="1" data-log-local="to" value="<c:out value='${fn:replace(logTo, " ", "T")}'/>">
        </div>
        <input type="hidden" name="from" data-log-hidden="from" value="<c:out value='${logFrom}'/>">
        <input type="hidden" name="to" data-log-hidden="to" value="<c:out value='${logTo}'/>">
        <div class="audit-toolbar">
            <button class="btn btn-primary" type="submit">查询</button>
            <button class="btn btn-outline-secondary" type="button" data-export="/api/admin/log/export">导出 Excel</button>
        </div>
    </form>
    <p class="form-hint">操作码与业务类型精确匹配；时间区间留空表示不限。结束时间早于开始时间会被拒绝。</p>
    <c:if test="${not empty logError}">
        <p class="form-hint text-danger" role="alert"><c:out value="${logError}"/></p>
    </c:if>
    <div class="results-bar mt-3">
        <h2>日志条目 <small data-log-total aria-live="polite">${results.total} 条</small></h2>
    </div>
    <div class="table-responsive" data-log-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">时间</th><th scope="col">操作人</th><th scope="col">操作码</th>
                <th scope="col">业务</th><th scope="col">结果</th><th scope="col">耗时</th><th scope="col">摘要</th>
            </tr></thead>
            <tbody data-log-rows><c:forEach var="row" items="${results.list}">
                <tr>
                    <td class="log-time"><c:out value="${fn:replace(row.createdAt, 'T', ' ')}"/></td>
                    <td>
                        <c:out value="${empty row.operatorAlias ? '系统' : row.operatorAlias}"/>
                        <small class="audit-result">
                            <c:choose>
                                <c:when test="${row.operatorRole eq 'admin'}">管理员</c:when>
                                <c:when test="${row.operatorRole eq 'student'}">学生</c:when>
                                <c:when test="${row.operatorRole eq 'club'}">社团</c:when>
                                <c:otherwise><c:out value="${row.operatorRole}"/></c:otherwise>
                            </c:choose>
                        </small>
                    </td>
                    <td><code><c:out value="${row.operation}"/></code></td>
                    <td>
                        <c:choose>
                            <c:when test="${empty row.bizType}">—</c:when>
                            <c:otherwise><c:out value="${row.bizType}"/><c:if test="${not empty row.bizId}"> #${row.bizId}</c:if></c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <c:choose>
                            <c:when test="${row.resultCode eq 0}"><span class="dict-status">成功</span></c:when>
                            <c:otherwise><span class="dict-status is-fail">失败 ${row.resultCode}</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td>${row.elapsedMs} ms</td>
                    <td class="log-summary"><c:out value="${row.summary}"/></td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-log-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前条件下没有日志" scope="request"/>
        <c:set var="emptyHint" value="放宽时间区间或清空操作码后再试。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
    <nav aria-label="分页" class="page-controls" data-pager>
        <c:if test="${results.pages gt 0}">
            <c:url var="previousUrl" value="/pages/admin/log">
                <c:param name="page" value="${results.page gt results.pages ? results.pages : results.page - 1}"/>
                <c:param name="pageSize" value="${results.pageSize}"/>
                <c:param name="operation" value="${logQuery.operation}"/>
                <c:param name="bizType" value="${logQuery.bizType}"/>
                <c:param name="operatorId" value="${logQuery.operatorId}"/>
                <c:param name="from" value="${logFrom}"/>
                <c:param name="to" value="${logTo}"/>
            </c:url>
            <c:url var="nextUrl" value="/pages/admin/log">
                <c:param name="page" value="${results.page + 1}"/>
                <c:param name="pageSize" value="${results.pageSize}"/>
                <c:param name="operation" value="${logQuery.operation}"/>
                <c:param name="bizType" value="${logQuery.bizType}"/>
                <c:param name="operatorId" value="${logQuery.operatorId}"/>
                <c:param name="from" value="${logFrom}"/>
                <c:param name="to" value="${logTo}"/>
            </c:url>
            <c:if test="${results.page gt 1}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${previousUrl}"/>" data-page="${results.page gt results.pages ? results.pages : results.page - 1}">上一页</a></c:if>
            <span>第 ${results.page} / ${results.pages} 页</span>
            <c:if test="${results.page lt results.pages}"><a class="btn btn-outline-primary btn-sm" href="<c:out value="${nextUrl}"/>" data-page="${results.page + 1}">下一页</a></c:if>
        </c:if>
    </nav>
</section>
