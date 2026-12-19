<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>个人中心</h1></div>
<section class="panel padded profile-card">
    <div class="profile-identity">
        <span class="profile-avatar-frame">
            <c:choose>
                <c:when test="${not empty me.avatarPath}">
                    <img class="profile-avatar" data-profile-avatar src="${ctx}/pages/media/avatars/${me.userId}" alt="我的头像">
                </c:when>
                <c:otherwise>
                    <img class="profile-avatar" data-profile-avatar alt="我的头像" hidden>
                    <span class="profile-avatar profile-avatar-empty" data-profile-avatar-empty aria-hidden="true">无</span>
                </c:otherwise>
            </c:choose>
        </span>
        <div><h2><c:out value="${profile.alias}"/></h2>
        <p><span data-profile-campus><c:out value="${profile.campus}"/></span><c:if test="${verified}"> <span class="verification">已认证</span></c:if></p>
        <p class="profile-contact">联系方式 <span data-profile-phone><c:out value="${empty me.phone ? '未填写' : me.phone}"/></span></p></div>
    </div>
    <div class="profile-credit"><span>信用分</span><strong><c:out value="${profile.creditScore}"/></strong></div>
</section>
<details class="panel padded section-gap" data-profile-edit>
    <summary>编辑资料</summary>
    <p class="form-hint">仅校区、联系方式与头像可自行修改。认证状态、信用分由系统生成，不能自改。</p>
    <form id="profile-form" class="mt-3" method="post" action="${ctx}/api/user/profile/update" novalidate>
        <label for="profile-campus" class="form-label">校区</label>
        <select id="profile-campus" class="form-select" name="campus">
            <option value="">未设置</option>
            <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>" ${me.campus eq entry.value ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
        </select>
        <label for="profile-phone" class="form-label mt-2">联系方式</label>
        <input id="profile-phone" class="form-control" name="phone" maxlength="32" placeholder="手机号或常用联系方式" value="<c:out value="${me.phone}"/>">
        <button class="btn btn-primary mt-3" type="submit">保存资料</button>
    </form>
    <form id="avatar-form" class="mt-3" method="post" action="${ctx}/api/user/avatar" enctype="multipart/form-data" novalidate>
        <label for="avatar-file" class="form-label">更换头像</label>
        <input class="form-control" id="avatar-file" name="file" type="file" accept="image/jpeg,image/png,image/webp" required>
        <p class="form-hint">支持 JPG、PNG、WebP，单张不超过 2 MB。上传成功后立即替换当前头像。</p>
        <button class="btn btn-outline-primary mt-2" type="submit">上传头像</button>
    </form>
</details>
<details class="panel padded section-gap">
    <summary>修改密码</summary>
    <p class="form-hint">新密码 6—20 位，需与当前密码不同。保存后会话凭证会刷新，页面将自动重新加载。</p>
    <form id="password-form" class="mt-3" method="post" action="${ctx}/api/user/password" novalidate>
        <label for="password-old" class="form-label">当前密码</label>
        <input class="form-control" id="password-old" name="oldPassword" type="password" required minlength="6" maxlength="20" autocomplete="current-password">
        <label for="password-new" class="form-label mt-2">新密码</label>
        <input class="form-control" id="password-new" name="newPassword" type="password" required minlength="6" maxlength="20" autocomplete="new-password">
        <label for="password-confirm" class="form-label mt-2">确认新密码</label>
        <input class="form-control" id="password-confirm" name="confirmPassword" type="password" required minlength="6" maxlength="20" autocomplete="new-password">
        <button class="btn btn-primary mt-3" type="submit">保存新密码</button>
    </form>
</details>
<section class="panel padded section-gap" aria-labelledby="profile-links-title">
    <h2 id="profile-links-title">我的记录与入口</h2>
    <p class="form-hint">常用功能已按场景合并：消息中心包含站内通知与匿名会话，我的流转包含普通流转与三人换物。</p>
    <div class="profile-hub-grid">
        <c:if test="${canPublish}"><a class="profile-hub-card" href="${ctx}/pages/publish"><strong>发布闲置</strong><span>拍照、定价或设置以物换物</span></a></c:if>
        <a class="profile-hub-card" href="#favorites"><strong>我的收藏</strong><span>想换、想买的物品都在这里</span></a>
        <c:if test="${role eq 'student'}"><a class="profile-hub-card" href="${ctx}/pages/trade"><strong>我的流转</strong><span>我发起/收到的申请，以及三人换物</span></a></c:if>
        <a class="profile-hub-card" href="${ctx}/pages/messages"><strong>消息中心</strong><span>站内通知、系统提醒与匿名会话</span></a>
        <a class="profile-hub-card" href="${ctx}/pages/modules/skill"><strong>技能大厅</strong><span>发布技能、发起邀约并查看回应</span></a>
        <a class="profile-hub-card" href="${ctx}/pages/modules/demand"><strong>求物广场</strong><span>发布求物，发现匹配物品与响应</span></a>
        <a class="profile-hub-card" href="${ctx}/pages/modules/departure"><strong>离校清单</strong><span>毕业季集中安排，到期授权转捐</span></a>
        <a class="profile-hub-card" href="${ctx}/pages/modules/activity"><strong>校园活动</strong><span>发现交换市集与公益活动</span></a>
    </div>
</section>
<c:if test="${role eq 'student'}">
    <section class="panel padded section-gap">
        <h2>校园身份认证</h2>
        <p role="status" data-verify-status>
            <c:choose>
                <c:when test="${verifyStatus eq 1}">邮箱已通过</c:when>
                <c:when test="${verifyStatus eq 2}">待人工复核</c:when>
                <c:when test="${verifyStatus eq 3}">人工复核通过</c:when>
                <c:when test="${verifyStatus eq 4}">人工复核驳回</c:when>
                <c:otherwise>未认证</c:otherwise>
            </c:choose>
        </p>
        <c:if test="${verifyStatus ne 2 and verifyStatus ne 3}">
            <details data-verify-panel>
                <summary>提交人工复核</summary>
                <form id="verify-form" class="mt-3" method="post" action="${ctx}/api/auth/verify" novalidate>
                    <label for="verify-real-name" class="form-label">真实姓名</label>
                    <input id="verify-real-name" class="form-control" name="realName" required maxlength="50">
                    <label for="verify-student-no" class="form-label mt-2">学号</label>
                    <input id="verify-student-no" class="form-control" name="studentNo" required maxlength="32">
                    <label for="verify-reason" class="form-label mt-2">申请理由</label>
                    <textarea id="verify-reason" class="form-control" name="reason" required maxlength="255"></textarea>
                    <button class="btn btn-primary mt-3" type="submit">提交复核</button>
                </form>
            </details>
        </c:if>
    </section>
</c:if>
<section class="panel padded section-gap" data-credit-root>
    <div class="results-bar">
        <h2>信用档案 <small data-credit-total aria-live="polite">加载中</small></h2>
        <span class="credit-score">当前信用分 <strong data-credit-score><c:out value="${profile.creditScore}"/></strong></span>
    </div>
    <p class="form-hint">信用分由系统按成交流转、举报处置与申诉结果生成，不能自行修改。以下为按时间倒序的变动流水。</p>
    <div class="table-responsive" data-credit-table hidden>
        <table class="table app-table align-middle">
            <thead><tr>
                <th scope="col">时间</th><th scope="col">变动</th><th scope="col">变动后</th>
                <th scope="col">原因</th><th scope="col">业务关联</th>
            </tr></thead>
            <tbody data-credit-rows></tbody>
        </table>
    </div>
    <div data-credit-empty hidden>
        <c:set var="emptyTitle" value="还没有信用变动记录" scope="request"/>
        <c:set var="emptyHint" value="完成一次流转、接受一次审核处置或申诉成功后，这里会出现对应流水。" scope="request"/>
        <jsp:include page="../fragments/empty.jsp"/>
    </div>
    <nav aria-label="信用流水分页" class="page-controls" data-pager></nav>
</section>
<c:set var="currentStatus" value="${itemMyQuery.status}"/>
<section class="panel padded section-gap" data-profile-items data-can-publish="${canPublish}">
    <template data-item-statuses><c:forEach var="label" items="${itemStatuses}"><span><c:out value="${label}"/></span></c:forEach></template>
    <div class="results-bar"><h2>我的物品 <small data-total aria-live="polite">${results.total} 件</small></h2><c:if test="${canPublish}"><a class="btn btn-primary" href="${ctx}/pages/publish">发布闲置</a></c:if></div>
    <nav class="status-tabs" aria-label="按状态筛选" data-status-tabs>
        <c:set var="isAll" value="${empty currentStatus}"/>
        <c:set var="isPending" value="${not empty currentStatus and currentStatus eq 0}"/>
        <c:set var="isLive" value="${not empty currentStatus and currentStatus eq 1}"/>
        <c:set var="isLocked" value="${not empty currentStatus and currentStatus eq 2}"/>
        <c:set var="isRejected" value="${not empty currentStatus and currentStatus eq 5}"/>
        <c:set var="isOffShelf" value="${not empty currentStatus and currentStatus eq 4}"/>
        <a class="btn btn-sm ${isAll ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile" data-status-filter="" aria-current="${isAll ? 'true' : 'false'}">全部</a>
        <a class="btn btn-sm ${isPending ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile?status=0" data-status-filter="0" aria-current="${isPending ? 'true' : 'false'}">待审核</a>
        <a class="btn btn-sm ${isLive ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile?status=1" data-status-filter="1" aria-current="${isLive ? 'true' : 'false'}">在售</a>
        <a class="btn btn-sm ${isLocked ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile?status=2" data-status-filter="2" aria-current="${isLocked ? 'true' : 'false'}">已锁定</a>
        <a class="btn btn-sm ${isRejected ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile?status=5" data-status-filter="5" aria-current="${isRejected ? 'true' : 'false'}">审核未通过</a>
        <a class="btn btn-sm ${isOffShelf ? 'btn-primary' : 'btn-outline-secondary'}" href="${ctx}/pages/profile?status=4" data-status-filter="4" aria-current="${isOffShelf ? 'true' : 'false'}">已下架</a>
    </nav>
    <div class="table-responsive" data-profile-table ${empty results.list ? 'hidden' : ''}>
        <table class="table app-table align-middle">
            <thead><tr><th scope="col">物品</th><th scope="col">流转方式</th><th scope="col">状态</th><th scope="col">操作</th></tr></thead>
            <tbody data-profile-rows><c:forEach var="item" items="${results.list}">
                <tr><td><c:out value="${item.title}"/></td><td>${item.tradeMode eq 'consign' ? '低价寄售' : '以物换物'}</td>
                <td><c:out value="${itemStatuses[item.status]}"/></td>
                <td class="row-actions"><a href="${ctx}/pages/items/${item.itemId}">查看</a>
                <c:if test="${canPublish and item.status ne 2 and item.status ne 3}"><a href="${ctx}/pages/items/${item.itemId}/edit">${item.status eq 4 or item.status eq 5 ? '编辑并重新提交审核' : '编辑'}</a></c:if>
                <c:if test="${item.status eq 1}"><button class="btn btn-link btn-sm" type="button" data-off-shelf="${item.itemId}">下架</button></c:if>
                <c:if test="${item.status ne 2 and item.status ne 3}"><button class="btn btn-link btn-sm text-danger" type="button" data-item-delete="${item.itemId}">删除</button></c:if></td></tr>
            </c:forEach></tbody>
        </table>
    </div>
    <div data-profile-empty ${empty results.list ? '' : 'hidden'}>
        <c:set var="emptyTitle" value="当前页没有物品" scope="request"/><jsp:include page="../fragments/empty.jsp"/>
    </div>
    <c:set var="pagerPath" value="/pages/profile" scope="request"/>
    <c:set var="pagerStatus" value="${itemMyQuery.status}" scope="request"/>
    <jsp:include page="../fragments/pager.jsp"/>
</section>
<section class="panel padded section-gap" id="favorites" aria-labelledby="favorites-title">
    <h2 id="favorites-title">我的收藏 <small data-favorite-count aria-live="polite">加载中</small></h2>
    <div class="list-group list-group-flush" data-favorite-list></div>
</section>
