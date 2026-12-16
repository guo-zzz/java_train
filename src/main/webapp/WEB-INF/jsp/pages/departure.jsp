<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div data-departure>
    <div class="page-heading">
        <h1>离校清单</h1>
        <p>把离校前需要流转的物品集中成一份清单。每件物品可以单独勾选授权到期转捐，并分别选择接收社团；到截止时间后，由系统按逐件授权设置生成快捐申请。</p>
    </div>

    <section class="panel padded">
        <div class="results-bar">
            <h2 data-departure-form-title>新建清单</h2>
            <button class="btn btn-outline-primary btn-sm" type="button" data-departure-reset hidden>取消编辑</button>
        </div>
        <form id="departure-form" class="mt-3" method="post" action="${ctx}/api/departure/save" novalidate>
            <input type="hidden" name="listId" data-departure-list-id>
            <label class="form-label" for="departure-name">清单名称</label>
            <input class="form-control" id="departure-name" name="name" required maxlength="100" placeholder="例如：毕业季清仓">
            <label class="form-label mt-2" for="departure-deadline">截止时间</label>
            <input class="form-control" id="departure-deadline" name="deadline" type="datetime-local" required>
            <p class="form-hint">截止时间必须晚于当前时间。到期时仍未明确的物品，按每件物品的授权设置生成转捐申请。</p>
            <label class="form-label mt-2" for="departure-club">默认接收社团（逐件未选时使用）</label>
            <select class="form-select" id="departure-club" name="clubId" data-departure-club>
                <option value="">暂不指定</option>
                <c:forEach var="club" items="${clubs}">
                    <option value="<c:out value="${club.value}"/>"><c:out value="${club.label}"/></option>
                </c:forEach>
            </select>
            <p class="form-hint">这里选择的社团会作为未逐件指定社团的物品的默认接收社团，可以留空；逐件授权转捐时，必须为该件物品选择接收社团或在上方设置默认社团。</p>
            <h3 class="mt-3">加入清单的在售物品</h3>
            <p class="form-hint">只有状态为「在售」且未被其他清单占用的物品可以加入。每件物品可单独勾选“授权到期转捐”并选择接收社团；编辑时，已流转或已转捐的明细会保留为不可移除的固定条目，不会被移除。</p>
            <div class="departure-picker" data-departure-items></div>
            <p class="form-hint" data-departure-items-empty hidden>你当前没有在售物品，先发布并通过审核后再回来。</p>
            <select hidden data-departure-campus-labels>
                <c:forEach var="campus" items="${campuses}">
                    <option value="<c:out value="${campus.value}"/>"><c:out value="${campus.label}"/></option>
                </c:forEach>
            </select>
            <button class="btn btn-primary mt-3" type="submit" data-departure-submit>保存清单</button>
        </form>
    </section>

    <section class="panel padded section-gap" data-departure-list>
        <div class="results-bar">
            <h2>我的清单 <small data-departure-total aria-live="polite">加载中</small></h2>
            <label class="visually-hidden" for="departure-status">按状态筛选</label>
            <select class="form-select form-select-sm" id="departure-status" data-departure-status>
                <option value="">全部状态</option>
                <option value="0">进行中</option>
                <option value="1">已处理</option>
                <option value="2">已关闭</option>
            </select>
        </div>
        <div class="table-responsive" data-departure-table hidden>
            <table class="table app-table align-middle">
                <thead>
                <tr>
                    <th scope="col">清单</th>
                    <th scope="col">截止时间</th>
                    <th scope="col">状态</th>
                    <th scope="col">物品数</th>
                    <th scope="col">已授权</th>
                    <th scope="col">操作</th>
                </tr>
                </thead>
                <tbody data-departure-rows></tbody>
            </table>
        </div>
        <div class="empty-state" data-departure-empty hidden>
            <h2>还没有离校清单</h2>
            <p>在上方填写名称与截止时间，勾选要流转的物品即可创建第一份清单。</p>
        </div>
        <nav class="results-bar" data-departure-pager-wrap><div data-pager></div></nav>
    </section>

    <section class="panel padded section-gap" data-departure-detail hidden>
        <div class="results-bar">
            <h2 data-departure-detail-title>清单详情</h2>
            <button class="btn btn-outline-primary btn-sm" type="button" data-departure-close>关闭清单</button>
        </div>
        <p class="form-hint" data-departure-detail-meta></p>
        <div class="table-responsive">
            <table class="table app-table align-middle">
                <thead>
                <tr>
                    <th scope="col">物品</th>
                    <th scope="col">状态</th>
                    <th scope="col">授权转捐</th>
                    <th scope="col">接收社团</th>
                </tr>
                </thead>
                <tbody data-departure-detail-items></tbody>
            </table>
        </div>
    </section>
</div>
