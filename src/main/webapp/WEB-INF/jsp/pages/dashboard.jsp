<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>数据看板</h1><p>查看校园内的发布、流转、求物响应和捐赠趋势。</p></div>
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
<select hidden data-stats-category-labels aria-hidden="true" tabindex="-1">
    <c:forEach var="category" items="${categories}">
        <option value="<c:out value='${category.value}'/>"><c:out value="${category.label}"/></option>
    </c:forEach>
</select>
<div class="metrics-grid metrics-grid-expanded section-gap" aria-label="统计摘要">
    <div class="panel metric" title="统计区间内有效发布的数量，来自总览接口（不按日累加）。">
        <span>有效发布</span><strong data-metric="publish">—</strong><small class="metric-hint">统计区间内有效发布</small>
    </div>
    <div class="panel metric" title="统计区间内已完成流转的订单数。">
        <span>完成流转</span><strong data-metric="complete">—</strong><small class="metric-hint">已完成流转的订单</small>
    </div>
    <div class="panel metric" title="统计区间内已入库的捐赠数。">
        <span>捐赠入库</span><strong data-metric="donation">—</strong><small class="metric-hint">已实际入库的捐赠</small>
    </div>
    <div class="panel metric" title="统计区间内确认违约的订单数。">
        <span>确认违约</span><strong data-metric="breach">—</strong><small class="metric-hint">确认违约的订单</small>
    </div>
    <div class="panel metric" title="统计区间内有效求物需求数。">
        <span>有效求物</span><strong data-metric="demand">—</strong><small class="metric-hint">有效求物需求</small>
    </div>
    <div class="panel metric" title="统计区间内已获得有效响应的求物数。">
        <span>已响应求物</span><strong data-metric="responded">—</strong><small class="metric-hint">已获得有效响应</small>
    </div>
    <div class="panel metric" title="求物响应率 = 已响应求物数 ÷ 有效求物数；分母为 0 时显示暂无数据。">
        <span>求物响应率</span><strong data-metric="responseRate">—</strong><small class="metric-hint">已响应求物 / 有效求物</small>
    </div>
    <div class="panel metric" title="求物首次有效响应的平均耗时；没有有效响应时显示暂无数据。">
        <span>首次响应耗时</span><strong data-metric="firstResponseSeconds">—</strong><small class="metric-hint">求物首次响应平均耗时</small>
    </div>
    <div class="panel metric" title="预约完成率 = 预约完成数 ÷ 预约总数；分母为 0 时显示暂无数据。">
        <span>预约完成率</span><strong data-metric="appointmentCompleteRate">—</strong><small class="metric-hint">预约完成数 / 预约总数</small>
    </div>
    <div class="panel metric" title="核销率 = 完成流转数 ÷（完成流转数 + 确认违约数）；分母为 0 时显示暂无数据。">
        <span>核销率</span><strong data-metric="verifyRate">—</strong><small class="metric-hint">完成数 /（完成数 + 违约数）</small>
    </div>
</div>
<p class="visually-hidden" data-stats-status role="status"></p>
<div class="charts-grid dashboard-charts section-gap" data-charts hidden>
    <section class="panel padded dashboard-chart-wide">
        <h2>发布与完成趋势</h2>
        <div class="chart" id="trend-chart" role="img" aria-label="有效发布与完成流转每日趋势"></div>
    </section>
    <section class="panel padded">
        <h2>发布方式分布</h2>
        <div class="chart" id="mode-chart" role="img" aria-label="以物换物和低价寄售的发布量"></div>
        <p data-no-distribution hidden>所选日期暂无流转方式统计。</p>
    </section>
    <section class="panel padded">
        <h2>发布分类分布</h2>
        <div class="chart" id="category-chart" role="img" aria-label="各分类的发布量"></div>
        <p data-no-category-distribution hidden>所选日期暂无分类统计。</p>
    </section>
    <section class="panel padded dashboard-chart-wide">
        <h2>流转转化漏斗</h2>
        <p class="form-hint">以统计区间内创建的普通流转单为同一批，按发起流转、确认接单、进入面交、完成核销逐级统计。</p>
        <div class="chart" id="funnel-chart" role="img" aria-label="发起流转、确认接单、进入面交、完成核销的流转单数"></div>
        <p data-no-funnel hidden>所选范围暂无流转漏斗数据。</p>
    </section>
</div>
<div class="panel section-gap" data-stats-empty hidden>
    <c:set var="emptyTitle" value="所选范围暂无统计" scope="request"/>
    <c:set var="emptyHint" value="调整日期或校区可查询其他统计记录。" scope="request"/>
    <jsp:include page="../fragments/empty.jsp"/>
</div>
