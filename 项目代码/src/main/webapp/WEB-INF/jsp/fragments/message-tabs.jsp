<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<nav class="hub-tabs" aria-label="消息功能">
    <a class="hub-tab ${page eq 'messages' ? 'is-active' : ''}" href="${ctx}/pages/messages" ${page eq 'messages' ? 'aria-current="page"' : ''}>
        <span class="hub-tab-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" focusable="false"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9Z"/><path d="M10 21h4"/></svg>
        </span>
        <span class="hub-tab-text"><strong>站内通知</strong><small>系统提醒与流转动态</small></span>
    </a>
    <a class="hub-tab ${activePage eq 'chat' ? 'is-active' : ''}" href="${ctx}/pages/modules/chat" ${activePage eq 'chat' ? 'aria-current="page"' : ''}>
        <span class="hub-tab-icon" aria-hidden="true">
            <svg viewBox="0 0 24 24" focusable="false"><path d="M21 11.5a8.38 8.38 0 0 1-8.5 8.5 8.5 8.5 0 0 1-3.8-.9L3 21l1.9-5.7A8.5 8.5 0 1 1 21 11.5Z"/><path d="M8 11h.01M12 11h.01M16 11h.01"/></svg>
        </span>
        <span class="hub-tab-text"><strong>匿名会话</strong><small>以代号交流，保护双方隐私</small></span>
    </a>
</nav>
