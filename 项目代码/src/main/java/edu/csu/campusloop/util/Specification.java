package edu.csu.campusloop.util;

import java.util.Locale;

/** 统一规格比较，原始规格按用户填写的形式展示。 */
public final class Specification {
    private Specification() {}

    public static String key(String specKey) {
        String stripped = specKey.strip();
        StringBuilder folded = new StringBuilder(stripped.length());
        for (int i = 0; i < stripped.length(); i++) {
            char ch = stripped.charAt(i);
            if (ch >= '\uFF01' && ch <= '\uFF5E') {
                ch = (char) (ch - 0xFEE0);
            } else if (ch == '\u3000') {
                ch = ' ';
            }
            folded.append(ch);
        }
        return java.text.Normalizer.normalize(folded.toString().toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFC);
    }
}
