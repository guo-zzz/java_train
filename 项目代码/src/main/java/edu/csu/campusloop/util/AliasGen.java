package edu.csu.campusloop.util;

public final class AliasGen {
    private AliasGen() {
    }

    public static String publicAlias() {
        return "校友-" + HashUtil.sha256(IdGen.token()).substring(0, 24);
    }

    public static String chatAlias(Integer sessionId, Integer userId) {
        return "校友-" + HashUtil.sha256(IdGen.token() + ":" + sessionId + ":" + userId).substring(0, 16);
    }
}
