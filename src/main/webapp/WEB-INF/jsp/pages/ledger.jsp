<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>捐赠台账</h1><p>导出本社团已入库的捐赠记录。</p></div>
<form class="panel padded dashboard-filters" id="ledger-form" novalidate>
    <div><label class="form-label" for="from">开始日期</label><input class="form-control" id="from" name="from" type="date" value="${dateFrom}" required></div>
    <div><label class="form-label" for="to">结束日期</label><input class="form-control" id="to" name="to" type="date" value="${dateTo}" required></div>
    <button class="btn btn-primary" type="submit" data-export="/api/donation/ledger/export">导出 Excel</button>
</form>

<section class="panel padded section-gap" data-ledger-list>
    <h2>入库记录</h2>
    <p role="status" data-ledger-count>正在读取…</p>
    <div class="table-responsive">
        <table class="table app-table">
            <thead><tr><th>编号</th><th>物品</th><th>入库时间</th><th>凭证</th></tr></thead>
            <tbody></tbody>
        </table>
    </div>
</section>
