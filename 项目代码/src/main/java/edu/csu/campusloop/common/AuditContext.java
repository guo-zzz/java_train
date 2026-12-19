package edu.csu.campusloop.common;

public final class AuditContext {
    private static final ThreadLocal<Change> CURRENT = new ThreadLocal<>();

    private AuditContext() {
    }

    record Change(Integer bizId, Integer before, Integer after, ResultCode reason, String detail) {
        String summary() {
            String base = "before=" + before + ", after=" + after + ", reason=" + (reason == null ? 0 : reason.code());
            return detail == null || detail.isBlank() ? base : base + ", detail=" + detail.strip();
        }
    }

    public static void change(Integer bizId, Integer before, Integer after, ResultCode reason) {
        change(bizId, before, after, reason, null);
    }

    /** 需要把操作依据（如关闭原因）写进审计摘要时使用；调用方保证 detail 已脱敏。 */
    public static void change(Integer bizId, Integer before, Integer after, ResultCode reason, String detail) {
        CURRENT.set(new Change(bizId, before, after, reason, detail));
    }

    static Change take() {
        Change change = CURRENT.get();
        CURRENT.remove();
        return change;
    }

    static void restore(Change previous) {
        if (previous != null) {
            CURRENT.set(previous);
        }
    }
}
