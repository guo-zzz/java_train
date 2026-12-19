package edu.csu.campusloop.common;

public enum ResultCode {
    SUCCESS(0, "操作成功"),
    PARAM_ERROR(1001, "请求参数不合法，请检查后重试"),
    NOT_LOGIN(1002, "登录已过期，请重新登录"),
    FORBIDDEN(1003, "无权执行该操作"),
    LOGIN_FAIL(1004, "账号或密码错误"),
    ACCOUNT_DISABLED(1005, "账号已停用，请联系管理员"),
    NOT_FOUND(1006, "内容不存在或已下线"),
    DUPLICATE(1007, "该标识已被占用"),
    TOO_FREQUENT(1010, "操作过于频繁，请稍后再试"),
    CAPTCHA_INVALID(1011, "验证码无效或已过期"),
    INVALID_IMAGE(2001, "图片超限或格式非法"),
    INVALID_AMOUNT(2002, "金额不合法"),
    ITEM_LIMIT(2003, "在售物品数量超限"),
    ITEM_LOCKED(2004, "物品已被抢先占用"),
    INVALID_STATE(2005, "状态不允许"),
    SKILL_LIMIT(2006, "技能数量超限"),
    SELF_ACTION(2007, "不能向自己发起"),
    DONATION_ITEM_UNAVAILABLE(2008, "物品状态不允许捐赠"),
    DUPLICATE_REVIEW(2009, "重复评价"),
    REVIEW_EXPIRED(2010, "超过评价期限"),
    INVALID_VERIFY_TOKEN(2011, "核销码无效或过期"),
    APPOINTMENT_EXPIRED(2012, "预约已超时关闭"),
    WRONG_PASSWORD(2013, "原密码错误"),
    ACTIVITY_FULL(2014, "名额已满"),
    DUPLICATE_JOIN(2015, "重复报名"),
    DEMAND_EXPIRED(2016, "需求已到期或失效"),
    SPEC_MISMATCH(2017, "规格或交接条件不匹配"),
    CHAT_CLOSED(2018, "会话已屏蔽或关闭"),
    INVALID_SWAP_CYCLE(2019, "三人闭环不成立"),
    CERTIFICATE_UNAVAILABLE(2020, "凭证尚不可用"),
    APPOINTMENT_CONFLICT(2021, "预约时间或点位冲突"),
    DUPLICATE_APPEAL(2023, "已提交积分申诉"),
    CREDIT_RESTRICTED(2024, "信用受限"),
    CLUB_UNAVAILABLE(2025, "社团暂停接收或范围不符"),
    DICT_IN_USE(2026, "字典被引用"),
    SIMILAR_DEMAND(2027, "存在相近有效需求"),
    IDEMPOTENCY_CONFLICT(2028, "幂等键参数冲突"),
    SYSTEM_ERROR(3001, "系统繁忙，请稍后重试"),
    DEPENDENCY_DOWN(3002, "依赖服务暂不可用，请稍后重试"),
    FILE_GEN_FAIL(3003, "文件生成失败，请稍后重试");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }
}
