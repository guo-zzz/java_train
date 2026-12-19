package edu.csu.campusloop.common;

import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class SafeJson {
    private static final Set<String> SENSITIVE = Set.of("password", "oldpassword", "newpassword", "passwordhash",
            "codevalue", "captcha", "verificationcode", "verifycode", "verifytoken", "verifytokenhash",
            "certificatetoken", "certificatetokenhash", "token", "secret", "studentno", "realname", "phone",
            "email", "rawmessage", "csrf", "csrftoken");
    private final ObjectMapper mapper;

    SafeJson(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    String response(Result<?> value) {
        requireSafeValue(value.data());
        JsonNode tree = mapper.valueToTree(value);
        var data = tree.get("data");
        check(data);
        return mapper.writeValueAsString(tree);
    }

    private void check(JsonNode node) {
        if (node == null) {
            return;
        }
        node.properties().forEach(entry -> {
            String key = entry.getKey().replace("_", "").toLowerCase(Locale.ROOT);
            BizException.isTrue(!SENSITIVE.contains(key), ResultCode.SYSTEM_ERROR);
            check(entry.getValue());
        });
        if (node.isArray()) {
            node.forEach(this::check);
        }
    }

    private void requireSafeValue(Object value) {
        if (value == null || value instanceof Number || value instanceof Boolean || value instanceof String) {
            return;
        }
        if (value instanceof Iterable<?> list) {
            list.forEach(this::requireSafeValue);
            return;
        }
        if (value instanceof Page<?> page) {
            page.list().forEach(this::requireSafeValue);
            return;
        }
        BizException.isTrue(value.getClass().isRecord() &&
                value.getClass().getPackageName().equals("edu.csu.campusloop.vo") &&
                !(value instanceof edu.csu.campusloop.vo.ChatMessageView), ResultCode.SYSTEM_ERROR);
    }
}
