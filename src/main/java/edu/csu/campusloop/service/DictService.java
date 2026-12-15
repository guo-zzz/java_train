package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DictCreateDto;
import edu.csu.campusloop.dto.DictDisableDto;
import edu.csu.campusloop.dto.DictUpdateDto;
import edu.csu.campusloop.vo.DictView;
import edu.csu.campusloop.vo.LegacyDictView;
import java.util.List;

/**
 * F12 字典维护：查询（API-048）、新增（API-049）、修改（API-050）、删除（API-051）。
 * 被业务数据引用的字典项只允许改 status 停用，删除会返回 2026。
 */
public interface DictService {
    Result<List<LegacyDictView>> get(String type);

    Result<DictView> save(String type, DictCreateDto input);

    Result<DictView> update(String type, DictUpdateDto input);

    Result<Boolean> disable(String type, DictDisableDto input);
}
