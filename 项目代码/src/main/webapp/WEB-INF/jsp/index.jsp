<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ include file="fragments/header.jsp" %>
<div class="site-shell ${(page eq 'dashboard' or page eq 'ledger' or page eq 'admin-audit' or page eq 'admin-config' or page eq 'admin-report' or page eq 'admin-log' or page eq 'admin-account') and empty accessCode ? 'management-shell' : ''}">
    <%@ include file="fragments/sidebar.jsp" %>
    <main id="main-content" class="site-main${home ? ' site-main-home' : ''}" tabindex="-1">
        <jsp:include page="fragments/page-trail.jsp"/>
        <c:choose>
            <c:when test="${not empty accessCode}">
                <section class="page-heading"><h1><c:out value="${pageTitle}"/></h1></section>
                <div class="empty-state panel" data-access-code="${accessCode}">
                    <c:choose>
                        <c:when test="${accessCode eq 1002}">
                            <h2>请先登录</h2>
                            <p>登录后即可访问此页面。</p>
                            <c:url var="loginUrl" value="/pages/login"><c:param name="next" value="${loginNext}"/></c:url>
                            <a class="btn btn-primary" href="<c:out value="${loginUrl}"/>">前往登录</a>
                        </c:when>
                        <c:otherwise>
                            <h2>你没有访问权限</h2>
                            <c:if test="${page eq 'publish'}">
                                <p>仅通过邮箱认证或人工复核的学生可发布和编辑闲置物品。</p>
                                <c:if test="${role eq 'student'}"><a href="${ctx}/pages/profile">前往个人中心查看认证状态</a></c:if>
                            </c:if>
                            <a class="btn btn-outline-primary" href="${ctx}/">返回首页</a>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:when>
            <c:when test="${home}">
                <jsp:include page="pages/home.jsp"/>
            </c:when>
            <c:otherwise>
                <jsp:include page="pages/${page}.jsp"/>
            </c:otherwise>
        </c:choose>
    </main>
</div>
<%@ include file="fragments/footer.jsp" %>
