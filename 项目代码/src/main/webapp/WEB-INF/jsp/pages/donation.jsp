<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div data-donation data-role="${role}">
    <div class="page-heading">
        <h1>闲置快捐</h1>
        <p>把不再需要的在售物品捐给校内接收社团，让闲置继续流转。</p>
    </div>

    <section class="panel padded donation-guide" aria-label="快捐流程说明">
        <h2>先申请，后入库</h2>
        <ul class="publish-help">
            <li>提交捐赠申请只是第一步，<strong>申请不等于入库</strong>：物品会先被锁定，等待接收社团审核。</li>
            <li>社团审核通过后进入待收货，<strong>审核通过不会出证</strong>。</li>
            <li>只有社团或管理员确认<strong>实际收货入库</strong>后，系统才生成 PDF 捐赠凭证；凭证生成完成可在此页下载。</li>
        </ul>
        <c:if test="${role eq 'student'}">
            <div class="related-entry">
                <span><strong>毕业季离校清单</strong>把离校物品集中整理，并可设置到期授权转捐。</span>
                <a class="btn btn-outline-primary btn-sm" href="${ctx}/pages/modules/departure">打开离校清单</a>
            </div>
        </c:if>
    </section>

    <c:if test="${role eq 'student'}">
        <section class="panel padded section-gap" aria-labelledby="donation-apply-title">
            <h2 id="donation-apply-title">申请捐赠</h2>
            <p class="form-hint">从你的在售物品中选择一件并指定接收社团。提交后物品会被锁定，直至审核完成或申请撤销。</p>
            <form id="donation-apply-form" class="mt-2" novalidate>
                <div class="form-grid">
                    <div>
                        <label class="form-label" for="donation-item">我的在售物品</label>
                        <select class="form-select" id="donation-item" name="itemId" required>
                            <option value="">请选择我的在售物品</option>
                        </select>
                    </div>
                    <div>
                        <label class="form-label" for="donation-club">接收社团</label>
                        <select class="form-select" id="donation-club" name="clubId" required>
                            <option value="">请选择接收社团</option>
                            <c:forEach var="club" items="${clubs}">
                                <option value="<c:out value='${club.value}'/>"><c:out value="${club.label}"/></option>
                            </c:forEach>
                        </select>
                    </div>
                </div>
                <p class="form-hint" data-donation-items-hint>正在加载我的在售物品…</p>
                <c:if test="${canPublish}"><p class="form-hint"><a href="${ctx}/pages/publish">没有合适的在售物品？去发布闲置</a></p></c:if>
                <button class="btn btn-primary" type="submit" data-donation-submit disabled>提交捐赠申请</button>
            </form>
        </section>
    </c:if>

    <section class="panel padded section-gap" data-donation-list>
        <div class="results-bar">
            <h2>捐赠申请 <small data-donation-total aria-live="polite">加载中</small></h2>
            <div>
                <label class="visually-hidden" for="donation-status">按状态筛选</label>
                <select class="form-select form-select-sm" id="donation-status" data-donation-status>
                    <option value="">全部状态</option>
                    <option value="0">待审核</option>
                    <option value="1">待收货</option>
                    <option value="2">已入库</option>
                    <option value="3">已拒收</option>
                    <option value="4">已撤销</option>
                </select>
            </div>
        </div>
        <p class="form-hint">学生只能看到自己的申请；社团看到本社团的申请；管理员看到全部申请。</p>
        <div class="table-responsive" data-donation-table hidden>
            <table class="table app-table align-middle">
                <thead>
                <tr>
                    <th scope="col">物品</th>
                    <th scope="col">接收社团</th>
                    <th scope="col">状态</th>
                    <th scope="col">凭证状态</th>
                    <th scope="col">入库时间</th>
                    <th scope="col">操作</th>
                </tr>
                </thead>
                <tbody data-donation-rows></tbody>
            </table>
        </div>
        <div class="empty-state" data-donation-empty hidden>
            <h2>暂无捐赠申请</h2>
            <p>切换状态筛选，或提交一份新的快捐申请。</p>
        </div>
        <nav aria-label="捐赠申请分页" class="page-controls" data-pager></nav>
    </section>
</div>
