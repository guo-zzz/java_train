<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>数据看板</h1><p>查看校园内的发布、流转和捐赠趋势。</p></div>
<form class="panel padded dashboard-filters" id="stats-form" novalidate>
    <div><label class="form-label" for="from">开始日期</label><input class="form-control" id="from" name="from" type="date" value="${dateFrom}" required></div>
    <div><label class="form-label" for="to">结束日期</label><input class="form-control" id="to" name="to" type="date" value="${dateTo}" required></div>
    <div><label class="form-label" for="campus">校区</label><select class="form-select" id="campus" name="campus">
        <option value="ALL">全部校区</option>
        <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
    </select></div>
    <button class="btn btn-primary" type="submit">查询</button>
    <button class="btn btn-outline-primary" type="button" data-export="/api/admin/stats/export">导出 Excel</button>
</form>
<div class="metrics-grid section-gap" aria-label="统计摘要">
    <div class="panel metric"><span>有效发布</span><strong data-metric="publish">—</strong></div>
    <div class="panel metric"><span>完成流转</span><strong data-metric="complete">—</strong></div>
    <div class="panel metric"><span>捐赠入库</span><strong data-metric="donation">—</strong></div>
    <div class="panel metric"><span>有效求物</span><strong data-metric="demand">—</strong></div>
</div>
<p class="visually-hidden" data-stats-status role="status"></p>
<div class="charts-grid section-gap" data-charts hidden>
    <section class="panel padded"><h2>发布与完成趋势</h2><div class="chart" id="trend-chart" role="img" aria-label="有效发布与完成流转每日趋势"></div></section>
    <section class="panel padded"><h2>发布方式分布</h2><div class="chart" id="mode-chart" role="img" aria-label="以物换物和低价寄售的发布量"></div><p data-no-distribution hidden>所选日期暂无流转方式统计。</p></section>
</div>
<div class="panel section-gap" data-stats-empty hidden>
    <c:set var="emptyTitle" value="所选范围暂无统计" scope="request"/>
    <c:set var="emptyHint" value="调整日期或校区可查询其他统计记录。" scope="request"/>
    <jsp:include page="../fragments/empty.jsp"/>
</div>
