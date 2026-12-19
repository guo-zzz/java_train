package edu.csu.campusloop.common;

import java.time.Duration;

public final class RedisKeys {
    public static final Duration USER_TAGS_TTL = Duration.ofDays(30);
    public static final Duration HOT_ITEMS_TTL = Duration.ofDays(1);
    public static final Duration RECOMMENDATIONS_TTL = Duration.ofMinutes(10);
    public static final Duration ITEM_VIEW_DEDUPE_TTL = Duration.ofHours(24);
    public static final Duration VERIFICATION_TTL = Duration.ofMinutes(5);
    public static final Duration DEMAND_TTL = Duration.ofMinutes(5);
    public static final Duration MARKET_TTL = Duration.ofMinutes(10);
    public static final Duration CHAT_RATE_TTL = Duration.ofMinutes(2);
    public static final Duration MAIL_RATE_TTL = Duration.ofMinutes(10);

    private RedisKeys() {
    }

    public static String userTags(int userId) { return "tag:user:" + userId; }
    public static String hotItems(String campus) { return "hot:item:" + campus; }
    public static String recommendations(int userId) { return "rec:user:" + userId; }
    public static String itemViewSeen(int userId, int itemId) { return "view:item:" + userId + ":" + itemId; }
    public static String hotSearch() { return "hot:search"; }
    public static String activityQuota(int id) { return "activity:quota:" + id; }
    public static String verifyCode(String emailHash) { return "verify:code:" + emailHash; }
    public static String hotDemand(String campus, int categoryId) { return "hot:demand:v111:" + campus + ":" + categoryId; }
    public static String marketPrice(String specHash) { return "market:price:" + specHash; }
    public static String chatRate(int userId, long minute) { return "rate:chat:" + userId + ":" + minute; }
    public static String mailRate(String emailHash) { return "rate:mail:" + emailHash; }
    public static String mailSourceRate(String sourceHash) { return "rate:mail:source:" + sourceHash; }
}
