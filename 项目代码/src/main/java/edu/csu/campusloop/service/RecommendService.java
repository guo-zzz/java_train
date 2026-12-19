package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.ItemHotQuery;
import edu.csu.campusloop.query.RecommendQuery;
import edu.csu.campusloop.vo.ItemSummary;
import edu.csu.campusloop.vo.RecommendedItem;
import java.util.List;

public interface RecommendService {
    Result<Page<RecommendedItem>> recommend(RecommendQuery query);

    Result<List<ItemSummary>> hot(ItemHotQuery query);

    List<Integer> recall(Integer userId);

    /** 商品详情的相似物品：同分类树内按课程、规格、交换意向与标题相近度排序，只返回其他卖家在售物品。 */
    List<ItemSummary> similar(Integer itemId);
}
