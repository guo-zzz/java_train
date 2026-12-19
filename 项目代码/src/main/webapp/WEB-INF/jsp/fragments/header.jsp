<%@ page pageEncoding="UTF-8" %>
<!doctype html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="csrf-token" content="${csrfToken}">
    <meta name="app-context" content="${ctx}">
    <title><c:out value="${pageTitle}"/> · 校园循环</title>
    <link rel="stylesheet" href="${ctx}/vendor/bootstrap/bootstrap.min.css">
    <link rel="stylesheet" href="${ctx}/css/app.css?v=20261219-header-modules">
    <script defer src="${ctx}/vendor/bootstrap/bootstrap.bundle.min.js"></script>
    <c:if test="${page eq 'dashboard' and empty accessCode}">
        <script defer src="${ctx}/vendor/echarts/echarts.min.js"></script>
    </c:if>
    <c:if test="${page eq 'trade'}">
        <script defer src="${ctx}/vendor/jsqr/jsQR.js"></script>
        <script defer src="${ctx}/js/scan.js"></script>
    </c:if>
    <script defer src="${ctx}/js/trade.js?v=20261219-click-trail"></script>
    <script defer src="${ctx}/js/community.js?v=20261219-click-trail"></script>
    <script defer src="${ctx}/js/breadcrumb.js?v=20261219-click-trail"></script>
    <script defer src="${ctx}/js/app.js?v=20261219-click-trail"></script>
</head>
<body class="${home ? 'home-landing' : ''}">
<a class="skip-link" href="#main-content">跳到主要内容</a>
<header class="site-header">
    <nav class="navbar navbar-expand-lg site-nav" aria-label="主导航">
        <div class="container-xl">
            <a class="navbar-brand brand" href="${ctx}/"><span class="brand-mark" aria-hidden="true">循</span>校园循环<span class="brand-tagline">中南校园循环 · 物尽其用</span></a>
            <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#primary-nav"
                    aria-controls="primary-nav" aria-expanded="false" aria-label="展开导航"><span class="navbar-toggler-icon"></span></button>
            <div class="collapse navbar-collapse" id="primary-nav">
                <c:set var="navItemsActive" value="${not home and (page eq 'catalog' or page eq 'detail')}"/>
                <c:set var="navDemandActive" value="${page eq 'community' and (activePage eq 'demand' or activePage eq 'skill')}"/>
                <nav class="site-module-links" aria-label="首页四大板块">
                    <a class="site-module-link module-items ${navItemsActive ? 'active' : ''}" href="${ctx}/pages/items" <c:if test="${navItemsActive}">aria-current="page"</c:if>>物品广场</a>
                    <a class="site-module-link module-demand ${navDemandActive ? 'active' : ''}" href="${ctx}/pages/modules/demand" <c:if test="${navDemandActive}">aria-current="page"</c:if>>求物广场</a>
                    <a class="site-module-link module-activity ${page eq 'activity' ? 'active' : ''}" href="${ctx}/pages/modules/activity" <c:if test="${page eq 'activity'}">aria-current="page"</c:if>>校园活动</a>
                    <a class="site-module-link module-donation ${page eq 'donation' ? 'active' : ''}" href="${ctx}/pages/donation" <c:if test="${page eq 'donation'}">aria-current="page"</c:if>>闲置快捐</a>
                </nav>
                <div class="navbar-nav nav-actions ms-auto">
                    <a class="nav-link ${page eq 'messages' ? 'active' : ''}" href="${ctx}/pages/messages">
                        消息 <span class="unread-count" data-unread-count hidden></span>
                    </a>
                    <c:choose>
                        <c:when test="${signedIn}">
                            <div class="nav-item dropdown">
                                <button class="nav-link dropdown-toggle" type="button" data-bs-toggle="dropdown" aria-expanded="false">个人中心</button>
                                <div class="dropdown-menu dropdown-menu-end">
                                    <a class="dropdown-item" href="${ctx}/pages/profile">我的主页</a>
                                    <c:if test="${role eq 'student'}"><a class="dropdown-item" href="${ctx}/pages/trade">我的流转</a></c:if>
                                    <c:if test="${role eq 'admin'}"><a class="dropdown-item" href="${ctx}/pages/dashboard">数据看板</a></c:if>
                                    <c:if test="${role eq 'club'}"><a class="dropdown-item" href="${ctx}/pages/ledger">捐赠台账</a></c:if>
                                    <button class="dropdown-item" type="button" data-logout>退出登录</button>
                                </div>
                            </div>
                        </c:when>
                        <c:otherwise><a class="nav-link ${page eq 'login' ? 'active' : ''}" href="${ctx}/pages/login">登录</a></c:otherwise>
                    </c:choose>
                    <c:if test="${canPublish}"><a class="btn btn-primary nav-publish" href="${ctx}/pages/publish">发布闲置</a></c:if>
                </div>
            </div>
        </div>
    </nav>
</header>
