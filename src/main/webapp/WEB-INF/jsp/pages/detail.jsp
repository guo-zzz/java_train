<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading">
    <a class="back-link" href="${ctx}/pages/items">返回物品广场</a>
    <h1><c:out value="${pageTitle}"/></h1>
</div>
<c:choose>
    <c:when test="${empty item}"><section class="panel"><jsp:include page="../fragments/empty.jsp"/></section></c:when>
    <c:otherwise>
        <div class="detail-layout">
            <section class="panel detail-gallery" aria-label="物品图片">
                <c:forEach var="image" items="${item.images}" varStatus="position">
                    <img src="${ctx}/pages/media/items/${item.itemId}/${position.index}" alt="物品图片 ${position.count}" loading="lazy">
                </c:forEach>
            </section>
            <section class="panel padded detail-panel">
                <h2><c:out value="${item.title}"/></h2>
                <p class="item-price"><c:choose><c:when test="${item.tradeMode eq 'consign'}">¥<c:out value="${item.price}"/></c:when><c:otherwise>以物换物</c:otherwise></c:choose></p>
                <button class="btn ${item.favorited ? 'btn-primary' : 'btn-outline-primary'} mb-3" type="button"
                        data-favorite-item="${item.itemId}" data-favorited="${item.favorited}" aria-pressed="${item.favorited}">
                    ${item.favorited ? '取消收藏' : '收藏'}
                </button>
                <dl class="item-facts">
                    <dt>规格</dt><dd><c:out value="${item.specKey}"/></dd>
                    <dt>成色</dt><dd><c:forEach var="entry" items="${conditions}"><c:if test="${entry.value eq item.conditionLevel}"><c:out value="${entry.label}"/></c:if></c:forEach></dd>
                    <dt>校区</dt><dd><c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq item.campus}"><c:out value="${entry.label}"/></c:if></c:forEach></dd>
                    <c:if test="${not empty item.expectItem}"><dt>希望交换</dt><dd><c:out value="${item.expectItem}"/></dd></c:if>
                    <dt>发布者代号</dt><dd><c:out value="${item.publisherAlias}"/></dd>
                </dl>
                <c:if test="${not empty item.auditRemark}"><h3>驳回原因</h3><p class="preserve-lines"><c:out value="${item.auditRemark}"/></p></c:if>
                <c:if test="${not empty item.description}"><h3>物品说明</h3><p class="preserve-lines"><c:out value="${item.description}"/></p></c:if>
            </section>
        </div>
    </c:otherwise>
</c:choose>
