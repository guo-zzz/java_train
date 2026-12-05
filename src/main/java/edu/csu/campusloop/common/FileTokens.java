package edu.csu.campusloop.common;

import edu.csu.campusloop.util.HashUtil;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileTokens {
    private final byte[] key;

    public FileTokens(@Value("${campus-loop.storage.signing-key:}") String configured) {
        try {
            key = configured.isBlank() ? new byte[0] : Base64.getDecoder().decode(configured.strip());
        } catch (IllegalArgumentException badFormat) {
            throw new IllegalArgumentException("campus-loop.storage.signing-key must be Base64");
        }
        if (key.length > 0 && key.length < 32) {
            throw new IllegalArgumentException("campus-loop.storage.signing-key must contain at least 32 bytes");
        }
    }

    public String handover(String kind, Integer id, String digest, LocalDateTime expiresAt) {
        return derive("handover:" + kind, id, digest, expiresAt.toString());
    }

    public boolean matchesHandover(String kind, Integer id, String digest, LocalDateTime expiresAt, String submitted) {
        if (digest == null || submitted == null || expiresAt == null) {
            return false;
        }
        return equal(digest, HashUtil.sha256(submitted)) ||
                key.length > 0 && equal(handover(kind, id, digest, expiresAt), submitted);
    }

    public String certificate(Integer id, String number, String digest) {
        return number + "." + derive("certificate", id, digest, number);
    }

    public boolean matchesCertificate(Integer id, String number, String digest, String submitted) {
        return digest != null && submitted != null && (equal(digest, HashUtil.sha256(submitted)) ||
                key.length > 0 && equal(certificate(id, number, digest), submitted));
    }

    private String derive(String kind, Integer id, String digest, String context) {
        BizException.isTrue(key.length > 0 && digest != null, ResultCode.FILE_GEN_FAIL);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            String data = kind + "|" + id + "|" + digest + "|" + context;
            var bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        } catch (GeneralSecurityException unavailable) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
    }

    private static boolean equal(String expected, String provided) {
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8));
    }
}
