package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.ClubQuery;
import edu.csu.campusloop.service.ClubService;
import edu.csu.campusloop.vo.ClubPublicView;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API-117 社团公开列表：免登录（白名单已配置），可按校区与状态过滤。 */
@RestController
@RequestMapping("/api/club")
public class ClubController {
    private final ClubService clubs;

    public ClubController(ClubService clubs) {
        this.clubs = clubs;
    }

    @GetMapping("/list")
    public Result<List<ClubPublicView>> list(ClubQuery query) {
        return clubs.list(query);
    }
}
