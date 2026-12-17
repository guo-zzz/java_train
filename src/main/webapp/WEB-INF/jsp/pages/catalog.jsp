<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:if test="${home}">
    <section class="home-hero panel">
        <div>
            <h1>让闲置在校园里继续流转</h1>
            <p>交换教材、器材和生活用品，也可以发布自己的闲置。</p>
            <a class="btn btn-light" href="#catalog-filters">浏览闲置</a>
        </div>
    </section>
</c:if>
<section class="page-heading">
    <c:choose><c:when test="${home}"><h2>物品广场</h2></c:when><c:otherwise><h1>物品广场</h1></c:otherwise></c:choose>
    <p>按分类、校区和流转方式查找在售物品。</p>
</section>
<div class="catalog-layout" data-catalog>
    <div class="panel filters" id="catalog-filters">
        <h2>筛选物品</h2>
        <form action="${ctx}${home ? '/' : '/pages/items'}" method="get" id="catalog-form">
            <input type="hidden" name="pageSize" value="${results.pageSize}">
            <label class="form-label" for="keyword">关键词</label>
            <input class="form-control" id="keyword" name="keyword" value="<c:out value="${filters.keyword}"/>" maxlength="100" placeholder="物品名称或规格">
            <label class="form-label" for="categoryId">分类</label>
            <select class="form-select" id="categoryId" name="categoryId">
                <option value="">全部分类</option>
                <c:forEach var="entry" items="${categories}"><option value="<c:out value="${entry.value}"/>" ${entry.value eq filters.categoryId ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
            </select>
            <label class="form-label" for="campus">校区</label>
            <select class="form-select" id="campus" name="campus">
                <option value="">全部校区</option>
                <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>" ${entry.value eq filters.campus ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
            </select>
            <label class="form-label" for="conditionLevel">成色</label>
            <select class="form-select" id="conditionLevel" name="conditionLevel">
                <option value="">全部成色</option>
                <c:forEach var="entry" items="${conditions}"><option value="<c:out value="${entry.value}"/>" ${entry.value eq filters.conditionLevel ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
            </select>
            <label class="form-label" for="tradeMode">流转方式</label>
            <select class="form-select" id="tradeMode" name="tradeMode">
                <option value="">全部方式</option>
                <option value="exchange" ${filters.tradeMode eq 'exchange' ? 'selected' : ''}>以物换物</option>
                <option value="consign" ${filters.tradeMode eq 'consign' ? 'selected' : ''}>低价寄售</option>
            </select>
            <label class="form-label" for="priceMin">寄售价格（元）</label>
            <div class="price-fields">
                <input class="form-control" type="number" id="priceMin" name="priceMin" min="0" step="0.01" value="<c:out value="${filters.priceMin}"/>" placeholder="最低">
                <span aria-hidden="true">–</span>
                <input class="form-control" type="number" name="priceMax" min="0" step="0.01" value="<c:out value="${filters.priceMax}"/>" placeholder="最高" aria-label="最高寄售价">
            </div>
            <div class="filter-actions">
                <button class="btn btn-primary" type="submit">应用筛选</button>
                <a class="btn btn-link" href="${ctx}${home ? '/' : '/pages/items'}" data-clear-filters>重置</a>
            </div>
        </form>
    </div>
    <section class="catalog-results" aria-labelledby="catalog-title">
        <div class="results-bar">
            <h2 id="catalog-title">在售物品 <small data-total aria-live="polite">${results.total} 件</small></h2>
            <label class="visually-hidden" for="sort">排序</label>
            <select class="form-select result-sort" id="sort" name="sort" form="catalog-form">
                <option value="" ${empty filters.sort ? 'selected' : ''}>最新发布</option>
                <option value="hot" ${filters.sort eq 'hot' ? 'selected' : ''}>浏览最多</option>
                <option value="price_asc" ${filters.sort eq 'price_asc' ? 'selected' : ''}>价格从低到高</option>
                <option value="price_desc" ${filters.sort eq 'price_desc' ? 'selected' : ''}>价格从高到低</option>
            </select>
        </div>
        <div class="item-grid" data-catalog-rows>
            <c:forEach var="item" items="${results.list}">
                <article class="item-card panel">
                    <a class="item-photo" href="${ctx}/pages/items/${item.itemId}" tabindex="-1" aria-hidden="true">
                        <c:choose><c:when test="${not empty item.cover}"><img src="${ctx}/pages/media/items/${item.itemId}/0" alt="" loading="lazy"></c:when><c:otherwise><span class="photo-placeholder">暂无图片</span></c:otherwise></c:choose>
                    </a>
                    <div class="item-caption">
                        <h3><a href="${ctx}/pages/items/${item.itemId}"><c:out value="${item.title}"/></a></h3>
                        <p class="item-meta">
                            <c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq item.campus}"><c:out value="${entry.label}"/></c:if></c:forEach>
                            <c:forEach var="entry" items="${conditions}"><c:if test="${entry.value eq item.conditionLevel}"> · <c:out value="${entry.label}"/></c:if></c:forEach>
                        </p>
                        <p class="item-price"><c:choose><c:when test="${item.tradeMode eq 'consign'}">¥<c:out value="${item.price}"/></c:when><c:otherwise>以物换物</c:otherwise></c:choose></p>
                    </div>
                </article>
            </c:forEach>
        </div>
        <div class="panel" data-catalog-empty ${empty results.list ? '' : 'hidden'}>
            <c:set var="emptyTitle" value="暂无符合条件的物品" scope="request"/>
            <c:set var="emptyHint" value="可以调整关键词或清除筛选后再试。" scope="request"/>
            <jsp:include page="../fragments/empty.jsp"/>
        </div>
        <c:set var="pagerPath" value="${home ? '/' : '/pages/items'}" scope="request"/>
        <jsp:include page="../fragments/pager.jsp"/>
    </section>
</div>

<section class="panel padded section-gap">
    <h2>还没找到合适的物品？</h2>
    <a class="btn btn-outline-success" href="${ctx}/pages/modules/demand">浏览求物或发布需求</a>
    <c:if test="${home}">
        <div class="mt-3 d-flex gap-2">
            <button class="btn btn-light" data-discover="hot">校区热门</button>
            <c:if test="${role eq 'student'}"><button class="btn btn-light" data-discover="recommend">为我推荐</button></c:if>
            <select class="form-select w-auto" aria-label="热门校区" id="hot-campus">
                <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
            </select>
        </div>
        <div id="discover-results" class="list-group mt-2" aria-live="polite"></div>
    </c:if>
</section>
