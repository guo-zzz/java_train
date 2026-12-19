<%@ page pageEncoding="UTF-8" %>
<c:if test="${(page eq 'dashboard' or page eq 'ledger' or page eq 'admin-audit' or page eq 'admin-config' or page eq 'admin-report' or page eq 'admin-log' or page eq 'admin-account') and empty accessCode}">
    <aside class="management-sidebar">
        <nav aria-label="角色菜单">
            <p class="sidebar-heading">${role eq 'admin' ? '管理工作台' : '社团工作台'}</p>
            <c:if test="${role eq 'admin'}">
                <a href="${ctx}/pages/dashboard" ${page eq 'dashboard' ? 'aria-current="page"' : ''}>数据看板</a>
                <a href="${ctx}/pages/admin/audit" ${page eq 'admin-audit' ? 'aria-current="page"' : ''}>内容审核</a>
                <a href="${ctx}/pages/trade">积分申诉</a>
                <a href="${ctx}/pages/admin/report" ${page eq 'admin-report' ? 'aria-current="page"' : ''}>举报处理</a>
                <a href="${ctx}/pages/admin/account" ${page eq 'admin-account' ? 'aria-current="page"' : ''}>账号与认证</a>
                <a href="${ctx}/pages/admin/log" ${page eq 'admin-log' ? 'aria-current="page"' : ''}>操作日志</a>
                <a href="${ctx}/pages/admin/config" ${page eq 'admin-config' ? 'aria-current="page"' : ''}>基础配置</a>
            </c:if>
            <c:if test="${role eq 'club'}"><a aria-current="page" href="${ctx}/pages/ledger">捐赠台账</a></c:if>
            <a href="${ctx}/pages/messages">消息中心</a>
            <a href="${ctx}/pages/profile">个人中心</a>
            <a href="${ctx}/">返回校园循环</a>
        </nav>
    </aside>
</c:if>
