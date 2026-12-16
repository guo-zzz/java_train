package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.RecommendQuery;
import edu.csu.campusloop.service.RecommendService;
import edu.csu.campusloop.vo.RecommendedItem;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/item")
public class RecommendController {
    private final RecommendService recommendations;

    public RecommendController(RecommendService recommendations) {
        this.recommendations = recommendations;
    }

    /** API-028：按当前用户标签推荐；登录由 AuthInterceptor 校验。 */
    @GetMapping("/recommend")
    public Result<Page<RecommendedItem>> recommend(@Valid RecommendQuery query) {
        return recommendations.recommend(query);
    }
}
