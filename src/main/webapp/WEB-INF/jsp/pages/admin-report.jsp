<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>举报处理</h1><p>举报按「提交 → 认领 → 授权读证据 → 处置」推进。只有认领人能查看证据并做出处置，处置依据必填。</p></div>
<section class="panel padded" data-report-root>
    <div class="results-bar">
        <h2>举报列表 <small data-report-total aria-live="polite">${results.total} 条</small></h2>
    </div>
    <nav class="status-tabs" aria-label="按状态筛选">
        <a class="btn btn-sm ${empty reportStatus ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/report">全部</a>
        <a class="btn btn-sm ${reportStatus eq 0 ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/report?status=0">待处理</a>
        <a class="btn btn-sm ${reportStatus eq 1 ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/report?status=1">调查中</a>
        <a class="btn btn-sm ${reportStatus eq 2 ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/report?status=2">已成立</a>
        <a class="btn btn-sm ${reportStatus eq 3 ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/report?status=3">不成立</a>
    </nav>
    <p class="form-hint">认领后举报进入「调查中」，同一举报只能被一名管理员认领；处置结论会通知举报人与被举报人。</p>
    <div class="table-responsive" data-report-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">编号</th><th scope="col">举报对象</th><th scope="col">举报原因</th>
                <th scope="col">状态</th><th scope="col">受理</th><th scope="col">提交时间</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-report-rows><c:forEach var="row" items="${results.list}">
                <tr data-report-row="${row.reportId}">
                    <td><code>#${row.reportId}</code></td>
                    <td>
                        <c:choose>
                            <c:when test="${row.targetType eq 'item'}"><a href="${ctx}/pages/items/${row.targetId}">物品 #${row.targetId}</a></c:when>
                            <c:when test="${row.targetType eq 'demand'}">求物 #${row.targetId}</c:when>
                            <c:when test="${row.targetType eq 'chat_message'}">私聊消息 #${row.targetId}</c:when>
                            <c:when test="${row.targetType eq 'user'}">用户 #${row.targetId}</c:when>
                            <c:otherwise><c:out value="${row.targetType}"/> #${row.targetId}</c:otherwise>
                        </c:choose>
                    </td>
                    <td class="report-reason"><c:out value="${row.reason}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${row.status eq 0}"><span class="dict-status is-pending">待处理</span></c:when>
                            <c:when test="${row.status eq 1}"><span class="dict-status is-doing">调查中</span></c:when>
                            <c:when test="${row.status eq 2}"><span class="dict-status">已成立</span></c:when>
                            <c:otherwise><span class="dict-status is-off">不成立</span></c:otherwise>
                        </c:choose>
                    </td>
                    <td>${row.handlerAssigned ? '已受理' : '未受理'}</td>
                    <td><c:out value="${fn:replace(row.createdAt, 'T', ' ')}"/></td>
                    <td class="row-actions">
                        <c:choose>
                            <c:when test="${row.status eq 0}">
                                <button class="btn btn-link btn-sm" type="button" data-report-claim="${row.reportId}">认领</button>
                            </c:when>
                            <c:when test="${row.status eq 1}">
                                <button class="btn btn-link btn-sm" type="button" data-report-evidence="${row.reportId}">查看证据</button>
                                <button class="btn btn-link btn-sm" type="button" data-report-handle="${row.reportId}">处置</button>
                            </c:when>
                            <c:otherwise><span class="audit-result">已结案</span></c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-report-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前筛选下没有举报" scope="request"/>
        <c:set var="emptyHint" value="用户提交举报后会出现在这里。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
    <c:set var="pagerPath" value="/pages/admin/report" scope="request"/>
    <c:set var="pagerStatus" value="${reportStatus}" scope="request"/>
    <jsp:include page="../fragments/pager.jsp"/>
</section>
<section class="panel padded section-gap" data-evidence-panel hidden>
    <div class="results-bar">
        <h2>聊天证据 <small data-evidence-scope></small></h2>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-evidence-close>收起</button>
    </div>
    <p class="form-hint">证据仅在认领后向核查人展示，内容为私聊原文，按审计要求不得外传或另存。</p>
    <ul class="evidence-list" data-evidence-list></ul>
    <p class="form-hint" data-evidence-empty hidden>该举报没有关联的聊天证据。</p>
</section>
<form class="panel padded section-gap" data-report-form hidden novalidate>
    <h2>处置举报 <span data-report-form-scope></span></h2>
    <p class="form-hint">处置结论提交后不可撤回。判「不成立」不改动任何业务实体；其余动作会同步影响目标物品或账号。</p>
    <label class="form-label" for="report-action">处置动作</label>
    <select class="form-select" id="report-action" name="action" required>
        <option value="">请选择处置动作</option>
        <option value="off_shelf">下架被举报物品</option>
        <option value="deduct">按规则扣减信用分</option>
        <option value="restrict">记录限制发布</option>
        <option value="ban">封禁账号</option>
        <option value="dismiss">举报不成立</option>
    </select>
    <label class="form-label mt-2" for="report-remark">处置依据（必填，500 字内）</label>
    <textarea class="form-control" id="report-remark" name="remark" rows="3" maxlength="500" required placeholder="写明核查过程与判定理由，举报人与被举报人都能看到结论"></textarea>
    <div class="audit-toolbar mt-3">
        <button class="btn btn-primary btn-sm" type="submit">提交处置</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-report-cancel>取消</button>
    </div>
</form>
