package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.OperLogService;
import edu.csu.campusloop.common.OwnershipGuard;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.DictCreateDto;
import edu.csu.campusloop.dto.DictDisableDto;
import edu.csu.campusloop.dto.DictUpdateDto;
import edu.csu.campusloop.entity.OperLog;
import edu.csu.campusloop.entity.SysDict;
import edu.csu.campusloop.mapper.SysDictMapper;
import edu.csu.campusloop.service.DictService;
import edu.csu.campusloop.util.JsonUtil;
import edu.csu.campusloop.vo.DictView;
import edu.csu.campusloop.vo.LegacyDictView;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.JsonNode;

@Service
public class DictServiceImpl implements DictService {
    /** 可维护的字典类型白名单，取自 sys_dict.dict_type 的注释。 */
    private static final Set<String> TYPES =
            Set.of("condition", "campus", "place", "credit_rule", "credit_level");

    private final SysDictMapper dictionary;
    private final OperLogService logs;
    private final OwnershipGuard ownership;
    private final JsonUtil json;

    public DictServiceImpl(SysDictMapper dictionary, OperLogService logs, OwnershipGuard ownership, JsonUtil json) {
        this.dictionary = dictionary;
        this.logs = logs;
        this.ownership = ownership;
        this.json = json;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<LegacyDictView>> get(String type) {
        ownership.requireAdmin();
        String checked = requireType(type);
        return Result.ok(dictionary.listByType(checked).stream()
                .map(row -> new LegacyDictView(row.dictCode, row.label, valueOf(row.valueJson), row.status, row.sortNo))
                .toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<DictView> save(String type, DictCreateDto input) {
        ownership.requireAdmin();
        String checked = requireType(type);
        String code = input.dictCode().strip();
        // uk_dict(type, code) 不含 is_deleted，历史软删的编码也算占用，先查再插给出可读的 1007。
        BizException.isTrue(dictionary.findByTypeAndCode(checked, code) == null, ResultCode.DUPLICATE);
        var row = new SysDict();
        row.dictType = checked;
        row.dictCode = code;
        row.label = input.label().strip();
        row.valueJson = input.valueJson() == null ? null : json.toJson(input.valueJson());
        row.status = Statuses.Dict.ENABLED.code();
        row.sortNo = input.sortNo() == null ? 0 : input.sortNo();
        BizException.isTrue(dictionary.insert(row) == 1, ResultCode.SYSTEM_ERROR);
        write("dict.create", checked, code, null, "label=" + row.label);
        return Result.ok(view(row));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<DictView> update(String type, DictUpdateDto input) {
        ownership.requireAdmin();
        String checked = requireType(type);
        String code = input.dictCode().strip();
        // 全为空的更新没有语义，先拦掉，否则 SQL 的 SET 子句为空会直接语法错误。
        BizException.isTrue(input.label() != null || input.valueJson() != null
                || input.status() != null || input.sortNo() != null, ResultCode.PARAM_ERROR);
        var row = dictionary.findForUpdate(checked, code);
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        Integer before = row.status;
        BizException.isTrue(dictionary.update(checked, code,
                input.label() == null ? null : input.label().strip(),
                input.valueJson() == null ? null : json.toJson(input.valueJson()),
                input.status(), input.sortNo()) == 1, ResultCode.NOT_FOUND);
        var saved = dictionary.findByTypeAndCode(checked, code);
        BizException.isTrue(saved != null, ResultCode.NOT_FOUND);
        write("dict.update", checked, code, before, "status=" + saved.status + ", label=" + saved.label);
        return Result.ok(view(saved));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<Boolean> disable(String type, DictDisableDto input) {
        ownership.requireAdmin();
        String checked = requireType(type);
        String code = input.dictCode().strip();
        var row = dictionary.findForUpdate(checked, code);
        BizException.isTrue(row != null, ResultCode.NOT_FOUND);
        // 被引用的字典项删除会破坏历史展示，只允许走修改接口把 status 置 0。
        BizException.isTrue(dictionary.countReferences(checked, code) == 0, ResultCode.DICT_IN_USE);
        BizException.isTrue(dictionary.softDelete(checked, code) == 1, ResultCode.NOT_FOUND);
        write("dict.delete", checked, code, row.status, "removed=true");
        return Result.ok(Boolean.TRUE);
    }

    private static String requireType(String raw) {
        String type = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        BizException.isTrue(TYPES.contains(type), ResultCode.PARAM_ERROR);
        return type;
    }

    private JsonNode valueOf(String stored) {
        return stored == null || stored.isBlank() ? null : json.parse(stored, JsonNode.class);
    }

    private DictView view(SysDict row) {
        return new DictView(row.id, row.dictType, row.dictCode, row.label, valueOf(row.valueJson),
                row.status, row.sortNo);
    }

    private void write(String operation, String type, String code, Integer before, String detail) {
        var actor = UserContext.current();
        var log = new OperLog();
        log.operatorId = actor == null ? null : actor.userId();
        log.operatorRole = actor == null ? "system" : actor.role().code();
        log.operation = operation;
        log.bizType = "dict";
        log.bizId = null;
        String summary = "type=" + type + ", code=" + code + (before == null ? "" : ", before=" + before);
        if (detail != null && !detail.isBlank()) {
            summary = summary + ", " + detail;
        }
        log.summary = clamp(summary, 1000);
        log.resultCode = ResultCode.SUCCESS.code();
        log.elapsedMs = 0;
        String requestId = MDC.get("requestId");
        log.requestId = requestId == null || requestId.isBlank() ? UUID.randomUUID().toString() : clamp(requestId, 64);
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            log.ip = attributes.getRequest().getRemoteAddr();
        }
        logs.critical(log);
    }

    private static String clamp(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 3) + "...";
    }
}
