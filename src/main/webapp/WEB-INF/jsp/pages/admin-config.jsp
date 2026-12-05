<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>基础配置</h1><p>维护成色标签、校区、常用地点、信用规则、信用等级与发布模板；停用后历史记录仍按原值展示。</p></div>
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
<section class="panel padded section-gap" data-template-admin>
    <div class="results-bar">
        <h2>发布模板 <small data-template-total aria-live="polite">${fn:length(templates)} 项</small></h2>
        <button class="btn btn-primary btn-sm" type="button" data-template-new>新增模板</button>
    </div>
    <p class="form-hint">模板用于发布页预填标题、分类、课程与规格，学生套用后仍需自行核对提交。列表只展示启用中的模板。</p>
    <div class="table-responsive" data-template-table ${empty templates ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">名称</th><th scope="col">预填标题</th><th scope="col">分类</th>
                <th scope="col">课程</th><th scope="col">规格</th><th scope="col">最近核对</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-template-rows><c:forEach var="row" items="${templates}">
                <tr data-template-row="${row.templateId}"
                    data-name="<c:out value='${row.name}'/>"
                    data-title="<c:out value='${row.title}'/>"
                    data-category="${row.categoryId}"
                    data-course="${row.courseId}"
                    data-spec="<c:out value='${row.specKey}'/>"
                    data-hint="<c:out value='${row.accessoryHint}'/>">
                    <td><c:out value="${row.name}"/></td>
                    <td><c:out value="${row.title}"/></td>
                    <td><c:forEach var="option" items="${categories}"><c:if test="${option.value eq row.categoryId}"><c:out value="${option.label}"/></c:if></c:forEach></td>
                    <td>
                        <c:choose>
                            <c:when test="${empty row.courseId}">不绑定</c:when>
                            <c:otherwise><c:forEach var="option" items="${courses}"><c:if test="${option.value eq row.courseId}"><c:out value="${option.label}"/></c:if></c:forEach></c:otherwise>
                        </c:choose>
                    </td>
                    <td><c:out value="${row.specKey}"/></td>
                    <td><c:out value="${fn:replace(row.checkedAt, 'T', ' ')}"/></td>
                    <td class="row-actions"><button class="btn btn-link btn-sm" type="button" data-template-edit>编辑</button></td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-template-empty ${empty templates ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="还没有发布模板" scope="request"/>
        <c:set var="emptyHint" value="点击「新增模板」建立第一个预填模板。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
</section>
<form class="panel padded section-gap" data-template-form hidden novalidate>
    <h2 data-template-form-title>新增模板</h2>
    <p class="form-hint">分类为必填；课程可留空，表示该模板不绑定具体课程。</p>
    <div class="dict-form-grid">
        <div><label class="form-label" for="template-name">模板名称</label><input class="form-control" id="template-name" name="name" maxlength="100" required></div>
        <div><label class="form-label" for="template-title">预填标题</label><input class="form-control" id="template-title" name="title" maxlength="80" required></div>
        <div><label class="form-label" for="template-spec">规格键</label><input class="form-control" id="template-spec" name="specKey" maxlength="120" required></div>
        <div><label class="form-label" for="template-category">分类</label>
            <select class="form-select" id="template-category" name="categoryId" required>
                <option value="">请选择分类</option>
                <c:forEach var="option" items="${categories}"><option value="<c:out value='${option.value}'/>"><c:out value="${option.label}"/></option></c:forEach>
            </select>
        </div>
        <div><label class="form-label" for="template-course">课程（可留空）</label>
            <select class="form-select" id="template-course" name="courseId">
                <option value="">不绑定课程</option>
                <c:forEach var="option" items="${courses}"><option value="<c:out value='${option.value}'/>"><c:out value="${option.label}"/></option></c:forEach>
            </select>
        </div>
    </div>
    <label class="form-label mt-2" for="template-hint">配件提示（可留空）</label>
    <input class="form-control" id="template-hint" name="accessoryHint" maxlength="255" placeholder="例如：含充电器与保护壳">
    <div class="audit-toolbar mt-3">
        <button class="btn btn-primary btn-sm" type="submit">保存</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-template-cancel>取消</button>
    </div>
</form>
