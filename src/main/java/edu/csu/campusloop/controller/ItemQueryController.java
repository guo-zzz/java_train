package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.CategoryQuery;
import edu.csu.campusloop.service.ItemQueryService;
import edu.csu.campusloop.vo.CategoryNode;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-032 分类树：免登录（白名单已配置），只出启用节点。 */
@RestController
@RequestMapping("/api/item")
public class ItemQueryController {
    private final ItemQueryService itemQuery;

    public ItemQueryController(ItemQueryService itemQuery) {
        this.itemQuery = itemQuery;
    }

    @GetMapping("/categories")
    public Result<List<CategoryNode>> categories(@Valid CategoryQuery query) {
        return itemQuery.categories(query);
    }
}
