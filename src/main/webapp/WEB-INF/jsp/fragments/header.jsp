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
    <link rel="stylesheet" href="${ctx}/css/app.css">
    <script defer src="${ctx}/vendor/bootstrap/bootstrap.bundle.min.js"></script>
    <c:if test="${page eq 'dashboard' and empty accessCode}">
        <script defer src="${ctx}/vendor/echarts/echarts.min.js"></script>
    </c:if>
    <c:if test="${page eq 'trade'}">
        <script defer src="${ctx}/vendor/jsqr/jsQR.js"></script>
        <script defer src="${ctx}/js/scan.js"></script>
    </c:if>
    <script defer src="${ctx}/js/trade.js"></script>
    <script defer src="${ctx}/js/community.js"></script>
    <script defer src="${ctx}/js/app.js"></script>
</head>
<body>
<a class="skip-link" href="#main-content">跳到主要内容</a>
<header class="site-header">
    <nav class="navbar navbar-expand-lg site-nav" aria-label="主导航">
        <div class="container-xl">
            <a class="navbar-brand brand" href="${ctx}/"><span class="brand-mark" aria-hidden="true">循</span>校园循环</a>
            <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#primary-nav"
                    aria-controls="primary-nav" aria-expanded="false" aria-label="展开导航"><span class="navbar-toggler-icon"></span></button>
            <div class="collapse navbar-collapse" id="primary-nav">
                <div class="navbar-nav primary-links me-auto">
                    <a class="nav-link ${home ? 'active' : ''}" href="${ctx}/">首页</a>
                    <a class="nav-link ${page eq 'catalog' and not home ? 'active' : ''}" href="${ctx}/pages/items">物品广场</a>
                    <a class="nav-link ${activePage eq 'demand' ? 'active' : ''}" href="${ctx}/pages/modules/demand">求物广场</a>
                    <a class="nav-link ${activePage eq 'activity' ? 'active' : ''}" href="${ctx}/pages/modules/activity">校园活动</a>
                    <a class="nav-link ${activePage eq 'donation' ? 'active' : ''}" href="${ctx}/pages/donation">闲置快捐</a>
                </div>
                <div class="navbar-nav nav-actions">
                    <a class="nav-link ${page eq 'messages' ? 'active' : ''}" href="${ctx}/pages/messages">
                        消息 <span class="unread-count" data-unread-count hidden></span>
                    </a>
                    <c:choose>
                        <c:when test="${signedIn}">
                            <div class="nav-item dropdown">
                                <button class="nav-link dropdown-toggle" type="button" data-bs-toggle="dropdown" aria-expanded="false">个人中心</button>
                                <div class="dropdown-menu dropdown-menu-end">
                                    <a class="dropdown-item" href="${ctx}/pages/profile">我的主页</a>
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
