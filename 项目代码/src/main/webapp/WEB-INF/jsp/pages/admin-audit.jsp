<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>内容审核后台</h1><p>发布者仅显示代号；审核结果按条反馈，单条失败不影响其他条目。</p></div>
<section class="panel padded" data-audit-root>
    <div class="results-bar">
        <h2>物品审核 <small data-audit-total aria-live="polite">${results.total} 条待审</small></h2>
        <div class="audit-toolbar">
            <span data-audit-selected>已选 0 项</span>
            <button class="btn btn-primary btn-sm" type="button" data-audit-batch="pass" disabled>批量通过</button>
            <button class="btn btn-outline-danger btn-sm" type="button" data-audit-batch="reject" disabled>批量驳回</button>
        </div>
    </div>
    <p class="form-hint">全选只作用于当前页。通过后物品进入在售，驳回必须填写原因，发布者会收到通知。</p>
    <div class="table-responsive" data-audit-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col" class="audit-check"><input class="form-check-input" type="checkbox" data-audit-all aria-label="全选本页物品"></th>
                <th scope="col">物品名称</th><th scope="col">发布者代号</th><th scope="col">提交时间</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-audit-rows><c:forEach var="row" items="${results.list}">
                <tr data-audit-row="${row.itemId}">
                    <td class="audit-check"><input class="form-check-input" type="checkbox" data-audit-check value="${row.itemId}" aria-label="选择 <c:out value="${row.title}"/>"></td>
                    <td><a href="${ctx}/pages/items/${row.itemId}"><c:out value="${row.title}"/></a><small class="audit-result" data-audit-result></small></td>
                    <td><c:out value="${empty row.ownerAlias ? '未知' : row.ownerAlias}"/></td>
                    <td><c:out value="${fn:replace(row.createdAt, 'T', ' ')}"/></td>
                    <td class="row-actions">
                        <button class="btn btn-link btn-sm" type="button" data-audit-one="pass">通过</button>
                        <button class="btn btn-link btn-sm text-danger" type="button" data-audit-one="reject">驳回</button>
                    </td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-audit-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前没有待审物品" scope="request"/>
        <c:set var="emptyHint" value="新提交的物品会出现在这里。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
    <c:set var="pagerPath" value="/pages/admin/audit" scope="request"/>
    <jsp:include page="../fragments/pager.jsp"/>
</section>
<form class="panel padded section-gap" data-audit-reason hidden novalidate>
    <h2>填写驳回原因</h2>
    <p class="form-hint" data-audit-scope></p>
    <label class="form-label" for="audit-remark">驳回原因（发布者可见）</label>
    <textarea class="form-control" id="audit-remark" name="remark" rows="2" maxlength="255" required></textarea>
    <div class="audit-toolbar mt-3">
        <button class="btn btn-danger btn-sm" type="submit">确认驳回</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-audit-cancel>取消</button>
    </div>
</form>
<section class="panel padded section-gap" data-audit-summary hidden>
    <h2>本次审核结果</h2>
    <p data-audit-summary-text role="status"></p>
    <ul class="audit-results" data-audit-summary-list></ul>
</section>
<section class="panel padded section-gap" data-demand-audit-root>
    <template data-campus-labels><c:forEach var="entry" items="${campuses}"><span data-code="<c:out value='${entry.value}'/>"><c:out value="${entry.label}"/></span></c:forEach></template>
    <div class="results-bar">
        <h2>求物审核 <small data-demand-total aria-live="polite">加载中</small></h2>
    </div>
    <p class="form-hint">求物通过审核后才会公开。驳回时请填写原因。</p>
    <p class="form-hint" data-demand-status role="status"></p>
    <div class="table-responsive" data-demand-table hidden>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">名称</th><th scope="col">需求者代号</th><th scope="col">类型</th>
                <th scope="col">校区</th><th scope="col">规格</th><th scope="col">预算</th>
                <th scope="col">最晚取用</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-demand-rows></tbody>
        </table>
    </div>
    <form class="panel padded mt-3" data-demand-reason hidden novalidate>
        <label class="form-label" for="demand-remark">驳回原因（必填，需求者可见）</label>
        <textarea class="form-control" id="demand-remark" name="remark" rows="2" maxlength="255" required></textarea>
        <div class="audit-toolbar mt-3">
            <button class="btn btn-danger btn-sm" type="submit">确认驳回</button>
            <button class="btn btn-outline-secondary btn-sm" type="button" data-demand-cancel>取消</button>
        </div>
    </form>
</section>
<a class="btn btn-outline-primary mt-3" href="${ctx}/pages/trade">查看并复核积分申诉</a>
