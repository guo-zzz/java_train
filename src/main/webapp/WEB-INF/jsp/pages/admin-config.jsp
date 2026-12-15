<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading"><h1>基础配置</h1><p>维护成色标签、校区、常用地点、信用规则、信用等级、发布模板以及课程与社团目录；停用后历史记录仍按原值展示。</p></div>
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
<section class="panel padded section-gap" data-course-admin>
    <div class="results-bar">
        <h2>课程目录 <small data-course-total aria-live="polite">${fn:length(courseRows)} 项</small></h2>
        <button class="btn btn-primary btn-sm" type="button" data-course-new>新增课程</button>
    </div>
    <p class="form-hint">课程编码全校唯一且不能与已停用的编码重复；本页只改名称、专业、校区与规格提示，课程状态由启用流程控制。</p>
    <div class="table-responsive" data-course-table ${empty courseRows ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">课程编码</th><th scope="col">名称</th><th scope="col">专业</th>
                <th scope="col">校区</th><th scope="col">规格提示</th><th scope="col">状态</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-course-rows><c:forEach var="row" items="${courseRows}">
                <tr data-course-row="${row.courseId}"
                    data-code="<c:out value='${row.courseCode}'/>"
                    data-name="<c:out value='${row.name}'/>"
                    data-major="<c:out value='${row.major}'/>"
                    data-campus="<c:out value='${row.campus}'/>"
                    data-hint="<c:out value='${row.specHint}'/>">
                    <td><code><c:out value="${row.courseCode}"/></code></td>
                    <td><c:out value="${row.name}"/></td>
                    <td><c:out value="${empty row.major ? '—' : row.major}"/></td>
                    <td class="cell-nowrap"><c:forEach var="option" items="${campuses}"><c:if test="${option.value eq row.campus}"><c:out value="${option.label}"/></c:if></c:forEach></td>
                    <td class="dict-value"><c:out value="${empty row.specHint ? '—' : row.specHint}"/></td>
                    <td><span class="dict-status ${row.status eq 1 ? '' : 'is-off'}">${row.status eq 1 ? '启用' : '停用'}</span></td>
                    <td class="row-actions"><button class="btn btn-link btn-sm" type="button" data-course-edit>编辑</button></td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-course-empty ${empty courseRows ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="课程目录还没有条目" scope="request"/>
        <c:set var="emptyHint" value="点击「新增课程」添加第一门课程。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
</section>
<form class="panel padded section-gap" data-course-form hidden novalidate>
    <h2 data-course-form-title>新增课程</h2>
    <p class="form-hint">课程编码为必填且不可与现有编码重复；编辑时编码同样可以修改，冲突会返回 1007。</p>
    <div class="dict-form-grid">
        <div><label class="form-label" for="course-code">课程编码</label><input class="form-control" id="course-code" name="courseCode" maxlength="32" required></div>
        <div><label class="form-label" for="course-name">课程名称</label><input class="form-control" id="course-name" name="name" maxlength="100" required></div>
        <div><label class="form-label" for="course-major">专业（可留空）</label><input class="form-control" id="course-major" name="major" maxlength="100"></div>
        <div><label class="form-label" for="course-campus">校区</label>
            <select class="form-select" id="course-campus" name="campus" required>
                <c:forEach var="option" items="${campuses}"><option value="<c:out value='${option.value}'/>"><c:out value="${option.label}"/></option></c:forEach>
            </select>
        </div>
    </div>
    <label class="form-label mt-2" for="course-hint">规格提示（可留空）</label>
    <input class="form-control" id="course-hint" name="specHint" maxlength="255" placeholder="例如：第 5 版，含习题册">
    <div class="audit-toolbar mt-3">
        <button class="btn btn-primary btn-sm" type="submit">保存</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-course-cancel>取消</button>
    </div>
</form>
<section class="panel padded section-gap" data-club-admin>
    <div class="results-bar">
        <h2>社团接收范围 <small data-club-total aria-live="polite">${fn:length(clubRows)} 项</small></h2>
        <button class="btn btn-primary btn-sm" type="button" data-club-new>新增社团</button>
    </div>
    <p class="form-hint">同一校区内社团名称唯一；暂停接收后社团无法再接收新的捐赠物品，历史台账仍可查看。</p>
    <div class="table-responsive" data-club-table ${empty clubRows ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">社团名称</th><th scope="col">校区</th><th scope="col">接收范围</th>
                <th scope="col">联系提示</th><th scope="col">状态</th><th scope="col">操作</th>
            </tr></thead>
            <tbody data-club-rows><c:forEach var="row" items="${clubRows}">
                <tr data-club-row="${row.id}"
                    data-name="<c:out value='${row.name}'/>"
                    data-campus="<c:out value='${row.campus}'/>"
                    data-scope="<c:out value='${row.acceptScope}'/>"
                    data-hint="<c:out value='${row.contactHint}'/>"
                    data-status="${row.status}">
                    <td><c:out value="${row.name}"/></td>
                    <td class="cell-nowrap"><c:forEach var="option" items="${campuses}"><c:if test="${option.value eq row.campus}"><c:out value="${option.label}"/></c:if></c:forEach></td>
                    <td class="dict-value"><c:out value="${row.acceptScope}"/></td>
                    <td class="dict-value"><c:out value="${empty row.contactHint ? '—' : row.contactHint}"/></td>
                    <td><span class="dict-status ${row.status eq 1 ? '' : 'is-off'}">${row.status eq 1 ? '接收中' : '已暂停'}</span></td>
                    <td class="row-actions"><button class="btn btn-link btn-sm" type="button" data-club-edit>编辑</button></td>
                </tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-club-empty ${empty clubRows ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="还没有社团条目" scope="request"/>
        <c:set var="emptyHint" value="点击「新增社团」登记第一个接收社团。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
</section>
<form class="panel padded section-gap" data-club-form hidden novalidate>
    <h2 data-club-form-title>新增社团</h2>
    <p class="form-hint">社团名称与校区组合唯一；暂停接收不删除历史台账。</p>
    <div class="dict-form-grid">
        <div><label class="form-label" for="club-name">社团名称</label><input class="form-control" id="club-name" name="name" maxlength="100" required></div>
        <div><label class="form-label" for="club-campus">校区</label>
            <select class="form-select" id="club-campus" name="campus" required>
                <c:forEach var="option" items="${campuses}"><option value="<c:out value='${option.value}'/>"><c:out value="${option.label}"/></option></c:forEach>
            </select>
        </div>
        <div><label class="form-label" for="club-status">接收状态</label>
            <select class="form-select" id="club-status" name="status">
                <option value="1">接收中</option>
                <option value="0">已暂停</option>
            </select>
        </div>
    </div>
    <label class="form-label mt-2" for="club-scope">接收范围</label>
    <textarea class="form-control" id="club-scope" name="acceptScope" rows="2" maxlength="500" required placeholder="例如：教材、文具、小家电"></textarea>
    <label class="form-label mt-2" for="club-hint">联系提示（可留空）</label>
    <input class="form-control" id="club-hint" name="contactHint" maxlength="255" placeholder="例如：每周三下午在二食堂门口收件">
    <div class="audit-toolbar mt-3">
        <button class="btn btn-primary btn-sm" type="submit">保存</button>
        <button class="btn btn-outline-secondary btn-sm" type="button" data-club-cancel>取消</button>
    </div>
</form>
<section class="panel padded section-gap" data-market-root>
    <div class="results-bar">
        <h2>市场价异常成交排除</h2>
    </div>
    <p class="form-hint">仅已完成寄售的成交单可提交核查排除（API-120）；排除只影响市场价参考统计，不改真实成交金额与完成状态。执行逻辑与统计服务由成员 4 接入，本表单先按契约完成参数校验与提交入口。</p>
    <form id="market-exclude-form" class="mt-2" data-market-form novalidate>
        <div class="dict-form-grid">
            <div>
                <label class="form-label" for="market-order-id">成交单号</label>
                <input class="form-control" id="market-order-id" name="orderId" type="number" min="1" step="1" required>
            </div>
        </div>
        <label class="form-label mt-2" for="market-reason">排除依据（必填）</label>
        <textarea class="form-control" id="market-reason" name="reason" rows="2" maxlength="255" required placeholder="例如：核查确认该笔成交价格明显偏离同规格正常成交"></textarea>
        <button class="btn btn-primary btn-sm mt-3" type="submit">提交排除</button>
    </form>
</section>
