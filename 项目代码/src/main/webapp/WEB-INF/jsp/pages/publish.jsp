<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<c:set var="editing" value="${not empty editItem}"/>
<div class="page-heading">
    <c:if test="${editing}"><a class="back-link" href="${ctx}/pages/profile">返回我的闲置</a></c:if>
    <h1>${editing ? '编辑闲置' : '发布闲置'}</h1>
    <p>${editing ? '提交后重新进入审核，审核期间不会公开展示。' : '填写物品信息，提交后进入审核。'}</p>
</div>
<c:choose>
<c:when test="${empty editItem and not empty emptyTitle}">
    <section class="panel"><jsp:include page="../fragments/empty.jsp"/></section>
</c:when>
<c:otherwise>
<c:if test="${not editing and not empty templates}">
    <section class="panel padded template-picker" data-template-picker>
        <div class="template-picker-heading">
            <h2>一键套用模板</h2>
            <p>选择常用模板预填标题、分类、课程、规格和配件提示，提交前仍可修改。</p>
        </div>
        <div class="template-options">
            <c:forEach var="template" items="${templates}">
                <button class="template-option" type="button" data-template-id="${template.templateId}">
                    <strong><c:out value="${template.name}"/></strong>
                    <small>最近核对 <c:out value="${fn:replace(template.checkedAt, 'T', ' ')}"/></small>
                </button>
            </c:forEach>
        </div>
        <p class="template-status" data-template-status aria-live="polite">模板不会自动提交，也不会填入成色、校区和流转方式。</p>
    </section>
</c:if>
<div class="publish-layout">
    <form class="panel padded" id="publish-form" method="post" action="${ctx}/api/item/${editing ? 'update' : 'publish'}"
          enctype="multipart/form-data" novalidate data-editing="${editing}">
        <c:if test="${editing}"><input type="hidden" name="itemId" value="${editItem.itemId}"></c:if>
        <c:if test="${not editing}"><input type="hidden" name="templateId" value=""></c:if>
        <h2>物品信息</h2>
        <div class="form-grid">
            <div class="full">
                <label for="title" class="form-label">物品名称</label>
                <input class="form-control" name="title" id="title" required minlength="4" maxlength="40" placeholder="例如：高等数学 上册" value="<c:out value="${editItem.title}"/>">
                <div class="invalid-feedback">请输入 4 至 40 个字符。</div>
            </div>
            <div>
                <label for="categoryId" class="form-label">分类</label>
                <select name="categoryId" id="categoryId" class="form-select" required>
                    <option value="">选择分类</option>
                    <c:forEach var="entry" items="${categories}"><option value="<c:out value="${entry.value}"/>" ${editItem.categoryId eq entry.value ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择分类。</div>
            </div>
            <div>
                <label for="courseId" class="form-label">关联课程（选填）</label>
                <select class="form-select" name="courseId" id="courseId">
                    <option value="">选择课程</option>
                    <c:forEach var="entry" items="${courses}"><option value="<c:out value="${entry.value}"/>" ${editItem.courseId eq entry.value ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
                </select>
            </div>
            <div class="full">
                <label for="specKey" class="form-label">版本或规格</label>
                <input class="form-control" id="specKey" name="specKey" required maxlength="120" placeholder="填写版次、型号或尺寸" value="<c:out value="${editItem.specKey}"/>">
                <div class="invalid-feedback">请填写版本或规格。</div>
            </div>
            <div>
                <label for="conditionLevel" class="form-label">成色</label>
                <select class="form-select" id="conditionLevel" name="conditionLevel" required>
                    <option value="">选择成色</option>
                    <c:forEach var="entry" items="${conditions}"><option value="<c:out value="${entry.value}"/>" ${editItem.conditionLevel eq entry.value ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择成色。</div>
            </div>
            <div>
                <label for="campus" class="form-label">校区</label>
                <select class="form-select" id="campus" name="campus" required>
                    <option value="">选择校区</option>
                    <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>" ${editItem.campus eq entry.value ? 'selected' : ''}><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择校区。</div>
            </div>
            <div>
                <label for="tradeMode" class="form-label">流转方式</label>
                <select class="form-select" id="tradeMode" name="tradeMode" required>
                    <option value="exchange" ${editItem.tradeMode eq 'exchange' ? 'selected' : ''}>以物换物</option>
                    <option value="consign" ${editItem.tradeMode eq 'consign' ? 'selected' : ''}>低价寄售</option>
                </select>
            </div>
            <div data-mode="exchange">
                <label for="expectItem" class="form-label">希望交换的物品</label>
                <input class="form-control" id="expectItem" name="expectItem" maxlength="200" required value="<c:out value="${editItem.expectItem}"/>">
                <div class="invalid-feedback">请填写希望交换的物品。</div>
            </div>
            <div data-mode="consign" hidden>
                <label for="price" class="form-label">寄售价格（元）</label>
                <input class="form-control" type="number" id="price" name="price" min="0.01" max="99999999.99" step="0.01" disabled value="<c:out value="${editItem.price}"/>">
                <div class="invalid-feedback">请填写有效的寄售价格。</div>
            </div>
            <div class="full">
                <label for="tradePlace" class="form-label">面交地点（选填）</label>
                <input class="form-control" id="tradePlace" name="tradePlace" maxlength="100" value="<c:out value="${editItem.tradePlace}"/>">
            </div>
            <div class="full">
                <label for="description" class="form-label">物品说明（选填）</label>
                <textarea class="form-control" id="description" name="description" rows="3" maxlength="500"><c:out value="${editItem.description}"/></textarea>
            </div>
            <div class="full uploads">
                <label class="form-label">物品图片</label>
                <c:if test="${editing}">
                    <div class="existing-images" data-existing-images>
                        <c:forEach var="imageId" items="${editItem.imageIds}" varStatus="position">
                            <label class="existing-image">
                                <input type="checkbox" name="keepImageIds" value="${imageId}" checked data-keep-image>
                                <img src="${ctx}/pages/media/items/${editItem.itemId}/${position.index}" alt="现有图片 ${position.count}">
                                <span>保留</span>
                            </label>
                        </c:forEach>
                    </div>
                </c:if>
                <label for="images" class="form-label">${editing ? '上传新图片（选填）' : '物品图片'}</label>
                <input class="form-control" type="file" id="images" name="images" ${editing ? '' : 'required'} multiple accept="image/jpeg,image/png,image/webp" aria-describedby="image-hint">
                <div class="invalid-feedback">请选择 1 至 5 张图片，每张不超过 2 MB。</div>
                <p id="image-hint">${editing ? '取消勾选即删除该图；保留与新上传合计 1 至 5 张，第一张为封面。' : '支持 JPG、PNG 和 WebP。第一张为封面。'}</p>
                <div class="image-preview" data-image-preview></div>
            </div>
        </div>
        <button class="btn btn-primary" type="submit">${editing ? '保存并重新提交审核' : '提交审核'}</button>
    </form>
    <aside class="panel padded publish-help">
        <h2>${editing ? '修改须知' : '发布前检查'}</h2>
        <c:choose>
            <c:when test="${editing}">
                <ul><li>改动会重新进入待审核，审核通过前不对外展示。</li><li>处于流转中的物品不可编辑，需先结束单据。</li><li>取消全部图片且未上传新图将无法保存。</li></ul>
            </c:when>
            <c:otherwise>
                <ul><li>确认版本、型号和使用痕迹。</li><li>上传能看清物品实际状态的照片。</li><li>选择校内公共地点面交。</li></ul>
            </c:otherwise>
        </c:choose>
    </aside>
</div>
</c:otherwise>
</c:choose>
