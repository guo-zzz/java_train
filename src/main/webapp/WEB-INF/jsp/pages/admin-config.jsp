<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>基础配置</h1><p>维护成色标签、校区、常用地点、信用规则与信用等级；停用后历史记录仍按原值展示。</p></div>
<section class="panel padded" data-dict-root data-dict-type="${dictType}">
    <nav class="status-tabs" aria-label="配置类型" data-dict-tabs>
        <a class="btn btn-sm ${dictType eq 'condition' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/config?type=condition" data-dict-link="condition">成色标签</a>
        <a class="btn btn-sm ${dictType eq 'campus' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/config?type=campus" data-dict-link="campus">校区</a>
        <a class="btn btn-sm ${dictType eq 'place' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/config?type=place" data-dict-link="place">常用地点</a>
        <a class="btn btn-sm ${dictType eq 'credit_rule' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/config?type=credit_rule" data-dict-link="credit_rule">信用规则</a>
        <a class="btn btn-sm ${dictType eq 'credit_level' ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/admin/config?type=credit_level" data-dict-link="credit_level">信用等级</a>
    </nav>
    <div class="results-bar">
        <h2>当前条目 <small data-dict-total aria-live="polite">${fn:length(entries)} 项</small></h2>
        <button class="btn btn-primary btn-sm" type="button" data-dict-new>新增条目</button>
    </div>
    <p class="form-hint">编码创建后不可修改；被业务数据引用的条目只能停用，不能删除。</p>
    <div class="table-responsive" data-dict-table ${empty entries ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">编码</th><th scope="col">名称</th><th scope="col">附加值</th>
                <th scope="col">排序</th><th scope="col">状态</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-dict-rows><c:forEach var="row" items="${entries}">
                <tr data-dict-row="${row.dictCode}" data-label="<c:out value='${row.label}'/>" data-value="<c:out value='${row.valueJson}'/>" data-sort="${row.sortNo}" data-status="${row.status}">
                    <td><code><c:out value="${row.dictCode}"/></code></td>
                    <td><c:out value="${row.label}"/></td>
                    <td class="dict-value"><c:out value="${empty row.valueJson ? '—' : row.valueJson}"/></td>
                    <td><c:out value="${row.sortNo}"/></td>
                    <td><span class="dict-status ${row.status eq 1 ? '' : 'is-off'}">${row.status eq 1 ? '启用' : '停用'}</span></td>
                    <td class="row-actions">
                        <button class="btn btn-link btn-sm" type="button" data-dict-edit>编辑</button>
                        <button class="btn btn-link btn-sm" type="button" data-dict-toggle>${row.status eq 1 ? '停用' : '启用'}</button>
                        <button class="btn btn-link btn-sm text-danger" type="button" data-dict-delete>删除</button>
                    </td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-dict-empty ${empty entries ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="该类型还没有条目" scope="request"/>
        <c:set var="emptyHint" value="点击「新增条目」添加第一条配置。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
</section>
<form class="panel padded section-gap" data-dict-form hidden novalidate>
    <h2 data-dict-form-title>新增条目</h2>
    <p class="form-hint" data-dict-form-hint>编码用于业务数据引用，创建后不可修改。</p>
    <div class="dict-form-grid">
        <div><label class="form-label" for="dict-code">编码</label><input class="form-control" id="dict-code" name="dictCode" maxlength="64" required></div>
        <div><label class="form-label" for="dict-label">名称</label><input class="form-control" id="dict-label" name="label" maxlength="100" required></div>
        <div><label class="form-label" for="dict-sort">排序</label><input class="form-control" id="dict-sort" name="sortNo" type="number" min="0" step="1" value="0"></div>
    </div>
    <label class="form-label" for="dict-value">附加值（JSON，可留空）</label>
    <textarea class="form-control" id="dict-value" name="valueJson" rows="2" placeholder='例如 {"delta": 2} 或 {"campus": "main"}'></textarea>
    <div class="audit-toolbar mt-3">
        <button class="btn btn-primary btn-sm" type="submit">保存</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-dict-cancel>取消</button>
    </div>
</form>
