package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.CategoryQuery;
import edu.csu.campusloop.vo.CategoryNode;
import java.util.List;

/** F02 物品分类查询：API-032 分类树，只出启用节点。 */
public interface ItemQueryService {
    Result<List<CategoryNode>> categories(CategoryQuery query);
}
