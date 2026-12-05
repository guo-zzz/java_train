package edu.csu.campusloop.common;

public final class UserContext {
    private static final ThreadLocal<Principal> CURRENT = new ThreadLocal<>();

    private UserContext() {
    }

    public record Principal(Integer userId, Role role, String campus, Integer clubId, Integer verifyStatus)
            implements java.io.Serializable {
    }

    public static Principal current() {
        return CURRENT.get();
    }

    public static Principal require() {
        Principal user = current();
        BizException.isTrue(user != null, ResultCode.NOT_LOGIN);
        return user;
    }

    static void bind(Principal user) {
        CURRENT.set(user);
    }

    static void clear() {
        CURRENT.remove();
    }
}
