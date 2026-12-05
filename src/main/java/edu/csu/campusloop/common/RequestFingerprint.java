package edu.csu.campusloop.common;

import edu.csu.campusloop.util.HashUtil;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
class RequestFingerprint {
    private final ObjectMapper mapper;

    RequestFingerprint(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    String hash(Object[] arguments) {
        List<Object> values = new ArrayList<>();
        for (Object argument : arguments) {
            if (!(argument instanceof ServletRequest || argument instanceof ServletResponse ||
                    argument instanceof HttpSession || argument instanceof BindingResult)) {
                values.add(normalize(argument));
            }
        }
        return HashUtil.sha256(mapper.writeValueAsString(values));
    }

    private Object normalize(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof MultipartFile file) {
            try (var stream = file.getInputStream()) {
                return Map.of("filename", String.valueOf(file.getOriginalFilename()), "type",
                        String.valueOf(file.getContentType()), "sha256", HashUtil.sha256(stream));
            } catch (IOException failure) {
                throw new BizException(ResultCode.INVALID_IMAGE);
            }
        }
        if (value instanceof Iterable<?> list) {
            List<Object> result = new ArrayList<>();
            list.forEach(element -> result.add(normalize(element)));
            return result;
        }
        if (value.getClass().isArray()) {
            List<Object> result = new ArrayList<>();
            for (int index = 0; index < java.lang.reflect.Array.getLength(value); index++) {
                result.add(normalize(java.lang.reflect.Array.get(value, index)));
            }
            return result;
        }
        if (value.getClass().isRecord()) {
            var result = new TreeMap<String, Object>();
            for (var field : value.getClass().getRecordComponents()) {
                try {
                    Object fieldValue = field.getAccessor().invoke(value);
                    if (fieldValue != null) {
                        result.put(field.getName(), normalize(fieldValue));
                    }
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException("Cannot read request field", failure);
                }
            }
            return result;
        }
        return canonical(mapper.valueToTree(value));
    }

    private Object canonical(JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> fields = new TreeMap<>();
            node.properties().forEach(entry -> {
                if (!entry.getValue().isNull()) {
                    fields.put(entry.getKey(), canonical(entry.getValue()));
                }
            });
            return fields;
        }
        if (node.isArray()) {
            List<Object> fields = new ArrayList<>();
            node.forEach(element -> fields.add(canonical(element)));
            return fields;
        }
        if (node.isNumber()) {
            return node.decimalValue().stripTrailingZeros();
        }
        return node;
    }
}
