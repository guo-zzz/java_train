<%@ page pageEncoding="UTF-8" %>
<div class="toast-container position-fixed bottom-0 end-0 p-3" id="toast-zone" aria-live="polite"></div>
<c:if test="${not home}">
<footer class="site-footer"><div class="container-xl"><span>校园循环</span><a href="${ctx}/pages/items">浏览闲置物品</a></div></footer>
</c:if>
<c:if test="${home}">
<footer class="home-footer">
    <div class="container-xl home-footer-inner">
        <div class="home-footer-school"><strong>中南大学</strong><span>校园闲置循环平台</span></div>
        <div class="home-footer-slogan"><p>让闲置流动 · 让善意循环</p><span>A CLEANER CAMPUS &nbsp; A BRIGHTER TOMORROW</span></div>
        <div class="home-footer-values"><span>循环</span><i>/</i><span>分享</span><i>/</i><span>成长</span></div>
    </div>
</footer>
</c:if>
</body>
</html>
