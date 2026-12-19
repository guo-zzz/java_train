<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${not home}">
<c:set var="trailNodeLabel" value="${pageTitle}"/>
<c:if test="${page eq 'detail' and not empty item.title}"><c:set var="trailNodeLabel" value="${item.title}"/></c:if>
<nav class="page-trail" aria-label="页面路径" data-trail-node="<c:out value='${trailNodeLabel}'/>">
    <ol>
        <li><a href="${ctx}/">首页</a></li>
        <c:choose>
            <c:when test="${page eq 'catalog'}">
                <li><span aria-current="page">物品广场</span></li>
            </c:when>
            <c:when test="${page eq 'detail'}">
                <li><a href="${ctx}/pages/items">物品广场</a></li>
                <li><span aria-current="page"><c:choose><c:when test="${not empty item.title}"><c:out value="${item.title}"/></c:when><c:otherwise>物品详情</c:otherwise></c:choose></span></li>
            </c:when>
            <c:when test="${page eq 'publish'}">
                <c:choose>
                    <c:when test="${not empty editItem}">
                        <li><a href="${ctx}/pages/profile">个人中心</a></li>
                        <li><span aria-current="page">编辑闲置</span></li>
                    </c:when>
                    <c:otherwise><li><span aria-current="page">发布闲置</span></li></c:otherwise>
                </c:choose>
            </c:when>
            <c:when test="${page eq 'profile'}"><li><span aria-current="page">个人中心</span></li></c:when>
            <c:when test="${page eq 'messages'}">
                <li><a href="${ctx}/pages/messages">消息中心</a></li>
                <li><span aria-current="page">站内通知</span></li>
            </c:when>
            <c:when test="${page eq 'community'}">
                <c:choose>
                    <c:when test="${activePage eq 'chat'}">
                        <li><a href="${ctx}/pages/messages">消息中心</a></li>
                        <li><span aria-current="page">匿名会话</span></li>
                    </c:when>
                    <c:when test="${activePage eq 'demand' or activePage eq 'skill'}">
                        <li><span class="page-trail-section">互助社区</span></li>
                        <li><span data-trail-base-label ${activePage eq 'demand' ? 'aria-current="page"' : ''}><c:out value="${pageTitle}"/></span></li>
                        <li><span data-trail-subview data-trail-base="<c:out value='${pageTitle}'/>" hidden></span></li>
                    </c:when>
                    <c:otherwise><li><span aria-current="page"><c:out value="${pageTitle}"/></span></li></c:otherwise>
                </c:choose>
            </c:when>
            <c:when test="${page eq 'donation'}"><li><span aria-current="page">闲置快捐</span></li></c:when>
            <c:when test="${page eq 'departure'}">
                <li><a href="${ctx}/pages/profile">个人中心</a></li>
                <li><span aria-current="page">离校清单</span></li>
            </c:when>
            <c:when test="${page eq 'activity'}"><li><span aria-current="page">校园活动</span></li></c:when>
            <c:when test="${page eq 'trade'}">
                <c:choose>
                    <c:when test="${role eq 'admin'}">
                        <li><a href="${ctx}/pages/dashboard">管理工作台</a></li>
                        <li><span aria-current="page">积分申诉</span></li>
                    </c:when>
                    <c:otherwise>
                        <li><a href="${ctx}/pages/profile">个人中心</a></li>
                        <li><a href="${ctx}/pages/trade">我的流转</a></li>
                        <li><span data-trail-subview data-trail-base="我的流转" aria-current="page"><c:choose><c:when test="${activePage eq 'swap'}">三人换物</c:when><c:otherwise>我发起的</c:otherwise></c:choose></span></li>
                    </c:otherwise>
                </c:choose>
            </c:when>
            <c:when test="${page eq 'dashboard' or page eq 'admin-audit' or page eq 'admin-config' or page eq 'admin-report' or page eq 'admin-log' or page eq 'admin-account'}">
                <li><a href="${ctx}/pages/dashboard">管理工作台</a></li>
                <li><span aria-current="page"><c:out value="${pageTitle}"/></span></li>
            </c:when>
            <c:when test="${page eq 'ledger'}">
                <li><span class="page-trail-section">社团工作台</span></li>
                <li><span aria-current="page">捐赠台账</span></li>
            </c:when>
            <c:when test="${page eq 'login'}"><li><span aria-current="page">登录</span></li></c:when>
            <c:otherwise><li><span aria-current="page"><c:out value="${pageTitle}"/></span></li></c:otherwise>
        </c:choose>
    </ol>
</nav>
</c:if>
