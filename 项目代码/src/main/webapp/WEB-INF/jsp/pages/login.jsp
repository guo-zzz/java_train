<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="login-layout panel">
    <div class="login-photo">
        <h1>校园循环</h1>
        <p>登录后发布闲置、查看消息和管理个人物品。</p>
    </div>
    <section class="login-fields">
        <h2>登录</h2>
        <form id="login-form" method="post" action="${ctx}/api/login" data-next="<c:out value="${afterLogin}"/>" novalidate>
            <label for="username" class="form-label">账号</label>
            <input class="form-control" id="username" name="username" autocomplete="username" required minlength="3" maxlength="30">
            <div class="invalid-feedback">请输入 3 至 30 个字符的账号。</div>
            <label for="password" class="form-label">密码</label>
            <input class="form-control" type="password" id="password" name="password" autocomplete="current-password" required minlength="6" maxlength="20">
            <div class="invalid-feedback">请输入 6 至 20 个字符的密码。</div>
            <button class="btn btn-primary" type="submit">登录</button>
        </form>
        <a href="${ctx}/pages/items">继续浏览公开物品</a>
        <details class="mt-3">
            <summary>注册学生账号</summary>
            <form id="register-form" class="mt-3" method="post" action="${ctx}/api/auth/register" novalidate>
                <label for="register-username" class="form-label">账号</label>
                <input id="register-username" class="form-control" name="username" autocomplete="username" required minlength="3" maxlength="30">
                <label for="register-password" class="form-label mt-2">密码</label>
                <input id="register-password" class="form-control" name="password" type="password" autocomplete="new-password" required minlength="6" maxlength="20">
                <label for="register-email" class="form-label mt-2">校园邮箱</label>
                <div class="input-group">
                    <input id="register-email" class="form-control" name="email" type="email" autocomplete="email" required maxlength="120">
                    <button type="button" class="btn btn-outline-primary" data-send-code>发送验证码</button>
                </div>
                <label for="register-code" class="form-label mt-2">邮箱验证码</label>
                <input id="register-code" class="form-control" name="code" inputmode="numeric" autocomplete="one-time-code" required pattern="[0-9]{6}">
                <label for="register-student-no" class="form-label mt-2">学号</label>
                <input id="register-student-no" class="form-control" name="studentNo" required maxlength="32">
                <label for="register-campus" class="form-label mt-2">校区</label>
                <select id="register-campus" class="form-select" name="campus" required>
                    <option value="">选择校区</option>
                    <c:forEach var="entry" items="${campuses}"><option value="<c:out value="${entry.value}"/>"><c:out value="${entry.label}"/></option></c:forEach>
                </select>
                <button class="btn btn-primary mt-3" type="submit">注册</button>
            </form>
        </details>
    </section>
</div>
