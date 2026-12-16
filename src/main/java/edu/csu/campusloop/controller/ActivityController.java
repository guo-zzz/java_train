package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.ActivityIdDto;
import edu.csu.campusloop.dto.ActivityJoinDto;
import edu.csu.campusloop.dto.ActivityPublishDto;
import edu.csu.campusloop.dto.ActivityUpdateDto;
import edu.csu.campusloop.query.ActivityQuery;
import edu.csu.campusloop.service.ActivityService;
import edu.csu.campusloop.vo.ActivityDetail;
import edu.csu.campusloop.vo.ActivityJoinView;
import edu.csu.campusloop.vo.ActivitySummary;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/activity")
public class ActivityController {
    private final ActivityService activities;

    public ActivityController(ActivityService activities) {
        this.activities = activities;
    }

    /** API-058：发布活动，仅管理员或社团。 */
    @PostMapping("/publish")
    @RequireRole({Role.ADMIN, Role.CLUB})
    public Result<ActivitySummary> publish(@Valid @RequestBody ActivityPublishDto input) {
        return activities.publish(input);
    }

    /** API-059：公开活动分页列表。 */
    @GetMapping("/list")
    public Result<Page<ActivitySummary>> list(ActivityQuery query) {
        return activities.list(query);
    }

    /** API-060：已认证学生报名；身份校验在 Service 内完成。 */
    @PostMapping("/join")
    public Result<ActivityJoinView> join(@Valid @RequestBody ActivityJoinDto input) {
        return activities.join(input);
    }

    /** API-061：公开活动详情，登录时额外返回本人报名状态。 */
    @GetMapping("/detail")
    public Result<ActivityDetail> detail(@Valid ActivityIdDto input) {
        return activities.detail(input);
    }

    /** API-081：编辑活动，仅管理员或活动所属社团。 */
    @PostMapping("/update")
    @RequireRole({Role.ADMIN, Role.CLUB})
    public Result<ActivitySummary> update(@Valid @RequestBody ActivityUpdateDto input) {
        return activities.update(input);
    }

    /** API-082：结束活动，仅管理员或活动所属社团。 */
    @PostMapping("/end")
    @RequireRole({Role.ADMIN, Role.CLUB})
    public Result<ActivitySummary> end(@Valid @RequestBody ActivityIdDto input) {
        return activities.end(input);
    }
}
