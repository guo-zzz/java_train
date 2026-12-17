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
}
