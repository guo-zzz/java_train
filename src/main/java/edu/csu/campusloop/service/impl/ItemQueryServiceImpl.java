package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.entity.Category;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.query.CategoryQuery;
import edu.csu.campusloop.service.ItemQueryService;
import edu.csu.campusloop.vo.CategoryNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ItemQueryServiceImpl implements ItemQueryService {
    private final CategoryMapper categories;

    public ItemQueryServiceImpl(CategoryMapper categories) {
        this.categories = categories;
    }

    @Override
    @Transactional(readOnly = true)
    public Result<List<CategoryNode>> categories(CategoryQuery query) {
        // 分类总量小（两级、十几个节点），一次取全部启用节点在内存建树，避免逐层回查。
        // findEnabled 已按 sort_no、id 排序，分组用 LinkedHashMap 保证同级顺序稳定。
        var rows = categories.findEnabled();
        Map<Integer, List<Category>> byParent = rows.stream()
                .filter(row -> row.parentId != null)
                .collect(Collectors.groupingBy(row -> row.parentId, LinkedHashMap::new, Collectors.toList()));
        List<Category> roots = rows.stream()
                .filter(row -> row.parentId == null)
                .toList();
        Integer parentId = query == null ? null : query.parentId();
        if (parentId == null) {
            return Result.ok(roots.stream().map(row -> node(row, byParent)).toList());
        }
        // 指定父节点时只回它的子树；父节点不存在或已停用即空数组（浏览类接口不额外报错）。
        return Result.ok(byParent.getOrDefault(parentId, List.of()).stream()
                .map(row -> node(row, byParent))
                .toList());
    }

    private static CategoryNode node(Category row, Map<Integer, List<Category>> byParent) {
        List<CategoryNode> children = byParent.getOrDefault(row.id, List.of()).stream()
                .map(child -> node(child, byParent))
                .toList();
        return new CategoryNode(row.id, row.name, row.parentId, row.sortNo, children);
    }
}
