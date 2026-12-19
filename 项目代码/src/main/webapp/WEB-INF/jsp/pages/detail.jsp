<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<div class="page-heading">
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
                <h2><c:out value="${item.title}"/>
                    <span class="badge fs-6 text-bg-${item.status eq 0 ? 'warning' : item.status eq 1 ? 'success' : item.status eq 2 ? 'primary' : item.status eq 5 ? 'danger' : 'secondary'}"><c:out value="${itemStatuses[item.status]}"/></span>
                </h2>
                <p class="item-price"><c:choose><c:when test="${item.tradeMode eq 'consign'}">¥<c:out value="${item.price}"/></c:when><c:otherwise>以物换物</c:otherwise></c:choose></p>
                <button class="btn ${item.favorited ? 'btn-primary' : 'btn-outline-primary'} mb-3" type="button"
                        data-favorite-item="${item.itemId}" data-favorited="${item.favorited}" aria-pressed="${item.favorited}">
                    ${item.favorited ? '取消收藏' : '收藏'}
                </button>
                <section class="seller-spotlight" aria-labelledby="seller-title">
                    <div class="seller-head">
                        <span class="seller-avatar" aria-hidden="true"><c:out value="${fn:substring(item.publisherAlias, 0, 1)}"/></span>
                        <div class="seller-id">
                            <span class="seller-kicker">卖家信息</span>
                            <h3 id="seller-title"><c:out value="${item.publisherAlias}"/></h3>
                            <c:choose>
                                <c:when test="${item.publisherVerified}"><span class="seller-verified">已通过校园认证</span></c:when>
                                <c:otherwise><span class="seller-unverified">校园认证未完成</span></c:otherwise>
                            </c:choose>
                        </div>
                    </div>
                    <dl class="seller-metrics">
                        <div class="seller-metric seller-credit seller-credit-${item.creditLevel}">
                            <dt>信用等级</dt>
                            <dd><c:choose><c:when test="${item.creditLevel eq 'excellent'}">优秀</c:when><c:when test="${item.creditLevel eq 'good'}">良好</c:when><c:when test="${item.creditLevel eq 'normal'}">一般</c:when><c:otherwise>受限</c:otherwise></c:choose></dd>
                        </div>
                        <div class="seller-metric">
                            <dt>常驻校区</dt>
                            <dd><c:set var="sellerCampusLabel" value=""/><c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq item.publisherCampus}"><c:set var="sellerCampusLabel" value="${entry.label}"/></c:if></c:forEach><c:choose><c:when test="${not empty sellerCampusLabel}"><c:out value="${sellerCampusLabel}"/></c:when><c:otherwise>未设置</c:otherwise></c:choose></dd>
                        </div>
                        <div class="seller-metric">
                            <dt>在售好物</dt>
                            <dd><c:out value="${item.publisherActiveItems}"/> <small>件</small></dd>
                        </div>
                    </dl>
                    <p class="seller-privacy">仅展示公开的代号、校区与信用信息；真实姓名、学号及手机号不会公开。</p>
                </section>
                <dl class="item-facts">
                    <dt>规格</dt><dd><c:out value="${item.specKey}"/></dd>
                    <dt>成色</dt><dd><c:forEach var="entry" items="${conditions}"><c:if test="${entry.value eq item.conditionLevel}"><c:out value="${entry.label}"/></c:if></c:forEach></dd>
                    <dt>校区</dt><dd><c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq item.campus}"><c:out value="${entry.label}"/></c:if></c:forEach></dd>
                    <c:if test="${not empty item.expectItem}"><dt>希望交换</dt><dd><c:out value="${item.expectItem}"/></dd></c:if>
                </dl>
                <section class="panel padded market-reference section-gap" data-market-reference
                         data-spec-key="<c:out value='${item.specKey}'/>"
                         data-course-id="${item.courseId}" data-category-id="${item.categoryId}">
                    <h3>同规格市场价参考</h3>
                    <p class="form-hint">仅统计近180天同规格已完成且有效的低价寄售成交；至少5笔才展示，样本不足不造值。</p>
                    <div class="market-reference-body" data-market-body>正在查询成交参考…</div>
                </section>
                <c:if test="${not empty item.auditRemark}"><h3>驳回原因</h3><p class="preserve-lines"><c:out value="${item.auditRemark}"/></p></c:if>
                <c:if test="${not empty item.description}"><h3>物品说明</h3><p class="preserve-lines"><c:out value="${item.description}"/></p></c:if>
            </section>
        </div>
                <c:if test="${role eq 'student' and tradeVerified and not item.mine and item.status eq 1}">
                    <button class="btn btn-outline-success mt-3" data-contact="${item.itemId}">匿名咨询物主</button>
                    <section class="panel padded section-gap" data-start-order="${item.itemId}" data-mode="${item.tradeMode}">
                        <h2>发起流转</h2>
                        <p>确认后将占用参与物品。寄售由双方确认实际金额，线下面交结算。</p>
                    </section>
                </c:if>
        <c:choose>
            <c:when test="${signedIn and role eq 'student' and verified and not item.mine}">
                <section class="panel padded section-gap" data-report-entry>
                    <button class="btn btn-outline-secondary btn-sm" type="button" data-report-toggle aria-expanded="false">举报该物品</button>
                    <form class="mt-3" data-report-entry-form data-target-id="${item.itemId}" hidden novalidate>
                        <label class="form-label" for="report-reason">举报原因</label>
                        <textarea class="form-control" id="report-reason" name="reason" rows="3" maxlength="500" required
                                  placeholder="请写明具体问题，例如描述与实物不符、疑似重复发布、涉嫌违规内容"></textarea>
                        <div class="invalid-feedback">请填写 1 至 500 字的举报原因。</div>
                        <p class="form-hint">举报会转给管理员核查；同一物品重复举报不会加快处理，恶意举报会计入信用记录。</p>
                        <div class="audit-toolbar mt-2">
                            <button class="btn btn-danger btn-sm" type="submit">提交举报</button>
                            <button class="btn btn-outline-secondary btn-sm" type="button" data-report-cancel>取消</button>
                        </div>
                    </form>
                </section>
            </c:when>
            <c:when test="${signedIn and role eq 'student' and not verified and not item.mine}">
                <section class="panel padded section-gap">
                    <p class="form-hint">完成实名认证后才能举报违规物品，认证结果可在个人中心查看。</p>
                </section>
            </c:when>
            <c:when test="${not signedIn}">
                <section class="panel padded section-gap">
                    <a class="btn btn-outline-secondary btn-sm" href="${ctx}/pages/login?next=/pages/items/${item.itemId}">登录后举报该物品</a>
                </section>
            </c:when>
        </c:choose>
        <section class="similar-section section-gap" aria-labelledby="similar-title">
            <div class="similar-heading">
                <div>
                    <span class="similar-eyebrow">发现更多</span>
                    <h2 id="similar-title">相似好物</h2>
                    <p>根据这件物品的分类、课程、规格和交换意向，为你找到其他卖家仍在售的相似物品。</p>
                </div>
                <a class="btn btn-outline-primary btn-sm" href="${ctx}/pages/items">查看物品广场 <span aria-hidden="true">→</span></a>
            </div>
            <c:choose>
                <c:when test="${not empty similarItems}">
                    <div class="similar-grid">
                        <c:forEach var="similar" items="${similarItems}">
                            <article class="item-card panel similar-card">
                                <a class="item-photo" href="${ctx}/pages/items/${similar.itemId}" tabindex="-1" aria-hidden="true">
                                    <c:choose><c:when test="${not empty similar.cover}"><img src="${ctx}/pages/media/items/${similar.itemId}/0" alt="" loading="lazy"></c:when><c:otherwise><span class="photo-placeholder">暂无图片</span></c:otherwise></c:choose>
                                    <span class="similar-tag">相似推荐</span>
                                </a>
                                <div class="item-caption">
                                    <h3><a href="${ctx}/pages/items/${similar.itemId}"><c:out value="${similar.title}"/></a></h3>
                                    <p class="item-meta"><c:out value="${similar.conditionLabel}"/> · <c:forEach var="entry" items="${campuses}"><c:if test="${entry.value eq similar.campus}"><c:out value="${entry.label}"/></c:if></c:forEach></p>
                                    <p class="item-price"><c:choose><c:when test="${similar.tradeMode eq 'consign'}">¥<c:out value="${similar.price}"/></c:when><c:otherwise>以物换物</c:otherwise></c:choose></p>
                                </div>
                            </article>
                        </c:forEach>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="similar-empty panel padded">
                        <span class="similar-empty-mark" aria-hidden="true">循</span>
                        <div><strong>暂时没有其他卖家的同类在售物品</strong><p>可以先看看物品广场里的其他好物，稍后再回来。</p></div>
                        <a class="btn btn-outline-primary btn-sm" href="${ctx}/pages/items">去物品广场</a>
                    </div>
                </c:otherwise>
            </c:choose>
        </section>
    </c:otherwise>
</c:choose>
