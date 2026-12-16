<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div data-activity-root data-role="${signedIn ? role : ''}">
    <div class="page-heading">
        <h1>校园活动</h1>
        <p>公开浏览校园内的循环流转与公益活动。管理员或所属社团可以发布、编辑和结束活动；学生可以用本人当前在售的物品报名参加。</p>
    </div>

    <c:if test="${role eq 'admin' or role eq 'club'}">
        <section class="panel padded" aria-labelledby="activity-form-title">
            <div class="results-bar">
                <h2 id="activity-form-title" data-activity-form-title>发布活动</h2>
            </div>
            <p class="form-hint">发布后活动即进入报名中；编辑时不能修改校区，结束后不可恢复。</p>
            <form id="activity-form" class="mt-2" novalidate>
                <input type="hidden" name="activityId">
                <div class="form-grid">
                    <div class="full">
                        <label class="form-label" for="activity-title">活动标题</label>
                        <input class="form-control" id="activity-title" name="title" type="text" required maxlength="100" placeholder="例如：毕业季旧书循环市集">
                    </div>
                    <div>
                        <label class="form-label" for="activity-campus">校区</label>
                        <select class="form-select" id="activity-campus" name="campus" required>
                            <option value="">请选择校区</option>
                            <c:forEach var="campus" items="${campuses}">
                                <option value="<c:out value='${campus.value}'/>"><c:out value="${campus.label}"/></option>
                            </c:forEach>
                        </select>
                        <p class="form-hint" data-activity-campus-hint hidden>编辑活动时不可修改校区。</p>
                    </div>
                    <div>
                        <label class="form-label" for="activity-location">活动地点</label>
                        <input class="form-control" id="activity-location" name="location" type="text" required maxlength="100" placeholder="例如：南校区图书馆前广场">
                    </div>
                    <div>
                        <label class="form-label" for="activity-start">开始时间</label>
                        <input class="form-control" id="activity-start" name="startAt" type="datetime-local" required>
                    </div>
                    <div>
                        <label class="form-label" for="activity-end">结束时间</label>
                        <input class="form-control" id="activity-end" name="endAt" type="datetime-local" required>
                    </div>
                    <div>
                        <label class="form-label" for="activity-quota">名额</label>
                        <input class="form-control" id="activity-quota" name="quota" type="number" min="1" step="1" required placeholder="至少 1 个名额">
                    </div>
                    <div class="full">
                        <label class="form-label" for="activity-description">活动说明</label>
                        <textarea class="form-control" id="activity-description" name="description" rows="3" maxlength="1000" placeholder="可选，最多 1000 字；编辑时清空可移除原说明"></textarea>
                    </div>
                </div>
                <div class="audit-toolbar">
                    <button class="btn btn-primary" type="submit" data-activity-submit>发布活动</button>
                    <button class="btn btn-outline-secondary" type="button" data-activity-cancel-edit hidden>取消编辑</button>
                </div>
            </form>
        </section>
    </c:if>

    <section class="panel padded section-gap" data-activity-list>
        <div class="results-bar">
            <h2>活动列表 <small data-activity-total aria-live="polite">加载中</small></h2>
            <div class="activity-filters">
                <div>
                    <label class="visually-hidden" for="activity-campus-filter">按校区筛选</label>
                    <select class="form-select form-select-sm" id="activity-campus-filter" data-activity-campus-filter>
                        <option value="">全部校区</option>
                        <c:forEach var="campus" items="${campuses}">
                            <option value="<c:out value='${campus.value}'/>"><c:out value="${campus.label}"/></option>
                        </c:forEach>
                    </select>
                </div>
                <div>
                    <label class="visually-hidden" for="activity-status-filter">按状态筛选</label>
                    <select class="form-select form-select-sm" id="activity-status-filter" data-activity-status-filter>
                        <option value="">全部状态</option>
                        <option value="0">草稿</option>
                        <option value="1">报名中</option>
                        <option value="2">进行中</option>
                        <option value="3">已结束</option>
                        <option value="4">已取消</option>
                    </select>
                </div>
            </div>
        </div>
        <p class="form-hint">列表展示社团上报的名额、已报名人数、参与人数与关联物品实际成交数。</p>
        <div class="activity-grid" data-activity-cards></div>
        <div data-activity-empty hidden>
            <c:set var="emptyTitle" value="暂无校园活动" scope="request"/>
            <c:set var="emptyHint" value="调整校区或状态筛选，或者稍后再来看看。" scope="request"/>
            <jsp:include page="../fragments/empty.jsp"/>
        </div>
        <nav aria-label="活动列表分页" class="page-controls" data-pager></nav>
    </section>

    <section class="panel padded section-gap" data-activity-detail hidden tabindex="-1" aria-label="活动详情">
        <div class="results-bar">
            <h2 data-activity-detail-title>活动详情</h2>
            <button class="btn btn-outline-secondary btn-sm" type="button" data-activity-detail-close>收起详情</button>
        </div>
        <dl class="activity-facts">
            <dt>状态</dt><dd><span class="dict-status is-off" data-activity-detail-status></span></dd>
            <dt>校区</dt><dd data-activity-detail-campus></dd>
            <dt>地点</dt><dd data-activity-detail-location></dd>
            <dt>开始时间</dt><dd data-activity-detail-start></dd>
            <dt>结束时间</dt><dd data-activity-detail-end></dd>
            <dt>报名名额</dt><dd data-activity-detail-joined></dd>
            <dt>我的报名状态</dt><dd data-activity-detail-myjoin></dd>
        </dl>
        <h3 class="mt-3">活动说明</h3>
        <p class="preserve-lines activity-description" data-activity-detail-description></p>
        <h3 class="mt-3">报名关联物品</h3>
        <ul class="activity-detail-items" data-activity-detail-items></ul>
        <p class="form-hint" data-activity-detail-items-empty hidden>暂无参展物品</p>
        <div class="activity-join" data-activity-join-area hidden>
            <h3>报名参加</h3>
            <c:choose>
                <c:when test="${not signedIn}">
                    <p class="form-hint">登录后即可报名参加校园活动。<a href="${ctx}/pages/login?next=/pages/modules/activity">前往登录</a></p>
                </c:when>
                <c:when test="${role ne 'student'}">
                    <p class="form-hint">仅已登录的学生可以报名参加活动。</p>
                </c:when>
                <c:otherwise>
                    <p class="form-hint" data-activity-join-note hidden></p>
                    <form id="activity-join-form" class="activity-join-form" hidden novalidate>
                        <div>
                            <label class="form-label" for="activity-join-item">携带一件物品（可不选）</label>
                            <select class="form-select" id="activity-join-item" name="itemId" data-activity-join-item>
                                <option value="">不携带物品</option>
                            </select>
                        </div>
                        <button class="btn btn-primary" type="submit" data-activity-join-submit>报名参加</button>
                    </form>
                    <p class="form-hint" data-activity-join-items-hint hidden></p>
                </c:otherwise>
            </c:choose>
        </div>
    </section>
</div>
