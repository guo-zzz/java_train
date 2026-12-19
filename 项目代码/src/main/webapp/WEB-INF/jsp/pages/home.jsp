<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<div class="home-scenery" aria-hidden="true">
    <img src="${ctx}/media/campus-pastel.svg" alt="">
</div>
<section class="home-portals" aria-labelledby="home-portals-title">
    <h1 id="home-portals-title" class="visually-hidden">校园循环 · 四大板块</h1>

    <a class="home-portal home-portal-items" href="${ctx}/pages/items">
        <div class="home-portal-top">
            <span class="home-portal-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false">
                    <path d="M5.2 8h13.6l1.1 12H4.1L5.2 8Z"/>
                    <path d="M9 8V6.2a3 3 0 0 1 6 0V8"/>
                    <path d="M9.1 13.2c2.8 2.7 5.3 1.9 6.8-1.1-2.9-.9-5.3-.2-6.8 1.1ZM12.5 11.6c-.3-1.7.4-3 2.3-3.8 1.1 1.7.6 3.1-2.3 3.8Z"/>
                </svg>
            </span>
            <span class="home-portal-number" aria-hidden="true">01</span>
            <span class="home-portal-arrow" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false"><path d="m9 5 7 7-7 7"/></svg>
            </span>
        </div>
        <div class="home-portal-copy">
            <h2>物品广场</h2>
            <p class="home-portal-desc"><span class="home-portal-phrase">浏览校园闲置好物，</span><span class="home-portal-phrase">一键发布</span></p>
        </div>
    </a>

    <a class="home-portal home-portal-demand" href="${ctx}/pages/modules/demand">
        <div class="home-portal-top">
            <span class="home-portal-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false">
                    <circle cx="10.3" cy="10.3" r="6.6"/>
                    <path d="m15.2 15.2 5.2 5.2"/>
                </svg>
            </span>
            <span class="home-portal-number" aria-hidden="true">02</span>
            <span class="home-portal-arrow" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false"><path d="m9 5 7 7-7 7"/></svg>
            </span>
        </div>
        <div class="home-portal-copy">
            <h2>求物广场</h2>
            <p class="home-portal-desc"><span class="home-portal-phrase">发布求购需求，</span><span class="home-portal-phrase">精准匹配</span></p>
        </div>
    </a>

    <a class="home-portal home-portal-activity" href="${ctx}/pages/modules/activity">
        <div class="home-portal-top">
            <span class="home-portal-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false">
                    <rect x="3" y="5" width="18" height="16" rx="3"/>
                    <path d="M3 10h18M8 3v4M16 3v4"/>
                    <path class="portal-icon-dots" d="M8 14h.01M12 14h.01M16 14h.01M8 17.5h.01M12 17.5h.01M16 17.5h.01"/>
                </svg>
            </span>
            <span class="home-portal-number" aria-hidden="true">03</span>
            <span class="home-portal-arrow" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false"><path d="m9 5 7 7-7 7"/></svg>
            </span>
        </div>
        <div class="home-portal-copy">
            <h2>校园活动</h2>
            <p class="home-portal-desc"><span class="home-portal-phrase">校园活动</span><span class="home-portal-phrase">与互助信息汇总</span></p>
        </div>
    </a>

    <a class="home-portal home-portal-donation" href="${ctx}/pages/donation">
        <div class="home-portal-top">
            <span class="home-portal-icon" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false">
                    <path d="M12 20s-7-4.35-7-10a4 4 0 0 1 7-2.65A4 4 0 0 1 19 10c0 5.65-7 10-7 10Z"/>
                    <path d="M8.2 11.3h2.2l1-2 1.3 4 1-2h2.1"/>
                </svg>
            </span>
            <span class="home-portal-number" aria-hidden="true">04</span>
            <span class="home-portal-arrow" aria-hidden="true">
                <svg viewBox="0 0 24 24" focusable="false"><path d="m9 5 7 7-7 7"/></svg>
            </span>
        </div>
        <div class="home-portal-copy">
            <h2>闲置快捐</h2>
            <p class="home-portal-desc"><span class="home-portal-phrase">闲置物品捐赠，</span><span class="home-portal-phrase">传递温暖</span></p>
        </div>
    </a>
</section>
