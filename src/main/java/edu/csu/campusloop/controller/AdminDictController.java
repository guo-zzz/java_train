package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.DictCreateDto;
import edu.csu.campusloop.dto.DictDisableDto;
import edu.csu.campusloop.dto.DictUpdateDto;
import edu.csu.campusloop.service.DictService;
import edu.csu.campusloop.vo.DictView;
import edu.csu.campusloop.vo.LegacyDictView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F12 字典维护：查询（API-048）、新增（API-049）、修改（API-050）、删除（API-051）。 */
@RestController
@RequireRole(Role.ADMIN)
@RequestMapping("/api/admin/dict")
public class AdminDictController {
    private final DictService dictionaries;

    public AdminDictController(DictService dictionaries) {
        this.dictionaries = dictionaries;
    }

    @GetMapping("/{type}")
    public Result<List<LegacyDictView>> get(@PathVariable String type) {
        return dictionaries.get(type);
    }

    @PostMapping("/{type}")
    public Result<DictView> create(@PathVariable String type, @Valid @RequestBody DictCreateDto input) {
        return dictionaries.save(type, input);
    }

    @PutMapping("/{type}")
    public Result<DictView> update(@PathVariable String type, @Valid @RequestBody DictUpdateDto input) {
        return dictionaries.update(type, input);
    }

    @DeleteMapping("/{type}")
    public Result<Boolean> delete(@PathVariable String type, @Valid @RequestBody DictDisableDto input) {
        return dictionaries.disable(type, input);
    }
}
