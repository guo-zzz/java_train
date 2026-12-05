package edu.csu.campusloop.common;

public final class AuditContext {
    private static final ThreadLocal<Change> CURRENT = new ThreadLocal<>();

    private AuditContext() {
    }

    record Change(Integer bizId, Integer before, Integer after, ResultCode reason) {
        String summary() {
            return "before=" + before + ", after=" + after + ", reason=" + (reason == null ? 0 : reason.code());
        }
    }

    public static void change(Integer bizId, Integer before, Integer after, ResultCode reason) {
        CURRENT.set(new Change(bizId, before, after, reason));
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
