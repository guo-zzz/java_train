<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="page-heading"><h1>发布闲置</h1><p>填写物品信息，提交后进入审核。</p></div>
<div class="publish-layout">
    <form class="panel padded" id="publish-form" method="post" action="${ctx}/api/item/publish" enctype="multipart/form-data" novalidate>
        <h2>物品信息</h2>
        <div class="form-grid">
            <div class="full">
                <label for="title" class="form-label">物品名称</label>
                <input class="form-control" name="title" id="title" required minlength="4" maxlength="40" placeholder="例如：高等数学 上册">
                <div class="invalid-feedback">请输入 4 至 40 个字符。</div>
            </div>
            <div>
                <label for="categoryId" class="form-label">分类</label>
                <select name="categoryId" id="categoryId" class="form-select" required>
                    <option value="">选择分类</option>
                    <c:forEach var="entry" items="${categories}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择分类。</div>
            </div>
            <div>
                <label for="courseId" class="form-label">关联课程（选填）</label>
                <select class="form-select" name="courseId" id="courseId">
                    <option value="">选择课程</option>
                    <c:forEach var="entry" items="${courses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
                </select>
            </div>
            <div class="full">
                <label for="specKey" class="form-label">版本或规格</label>
                <input class="form-control" id="specKey" name="specKey" required maxlength="120" placeholder="填写版次、型号或尺寸">
                <div class="invalid-feedback">请填写版本或规格。</div>
            </div>
            <div>
                <label for="conditionLevel" class="form-label">成色</label>
                <select class="form-select" id="conditionLevel" name="conditionLevel" required>
                    <option value="">选择成色</option>
                    <c:forEach var="entry" items="${conditions}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择成色。</div>
            </div>
            <div>
                <label for="campus" class="form-label">校区</label>
                <select class="form-select" id="campus" name="campus" required>
                    <option value="">选择校区</option>
                    <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <div class="invalid-feedback">请选择校区。</div>
            </div>
            <div>
                <label for="tradeMode" class="form-label">流转方式</label>
                <select class="form-select" id="tradeMode" name="tradeMode" required>
                    <option value="exchange">以物换物</option><option value="consign">低价寄售</option>
                </select>
            </div>
            <div data-mode="exchange">
                <label for="expectItem" class="form-label">希望交换的物品</label>
                <input class="form-control" id="expectItem" name="expectItem" maxlength="200" required>
                <div class="invalid-feedback">请填写希望交换的物品。</div>
            </div>
            <div data-mode="consign" hidden>
                <label for="price" class="form-label">寄售价格（元）</label>
                <input class="form-control" type="number" id="price" name="price" min="0.01" max="99999999.99" step="0.01" disabled>
                <div class="invalid-feedback">请填写有效的寄售价格。</div>
            </div>
            <div class="full">
                <label for="tradePlace" class="form-label">面交地点（选填）</label>
                <input class="form-control" id="tradePlace" name="tradePlace" maxlength="100">
            </div>
            <div class="full">
                <label for="description" class="form-label">物品说明（选填）</label>
                <textarea class="form-control" id="description" name="description" rows="3" maxlength="500"></textarea>
            </div>
            <div class="full uploads">
                <label for="images" class="form-label">物品图片</label>
                <input class="form-control" type="file" id="images" name="images" required multiple accept="image/jpeg,image/png,image/webp" aria-describedby="image-hint">
                <div class="invalid-feedback">请选择 1 至 5 张图片，每张不超过 2 MB。</div>
                <p id="image-hint">支持 JPG、PNG 和 WebP。第一张为封面。</p>
                <div class="image-preview" data-image-preview></div>
            </div>
        </div>
        <button class="btn btn-primary" type="submit">提交审核</button>
    </form>
    <aside class="panel padded publish-help">
        <h2>发布前检查</h2>
        <ul><li>确认版本、型号和使用痕迹。</li><li>上传能看清物品实际状态的照片。</li><li>选择校内公共地点面交。</li></ul>
    </aside>
</div>
