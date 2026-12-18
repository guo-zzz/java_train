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
                <h2><c:out value="${item.title}"/>
                    <span class="badge fs-6 text-bg-${item.status eq 0 ? 'warning' : item.status eq 1 ? 'success' : item.status eq 2 ? 'primary' : item.status eq 5 ? 'danger' : 'secondary'}"><c:out value="${itemStatuses[item.status]}"/></span>
                </h2>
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
    </c:otherwise>
</c:choose>
