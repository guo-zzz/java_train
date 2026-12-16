package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.SkillIdDto;
import edu.csu.campusloop.dto.SkillPublishDto;
import edu.csu.campusloop.dto.SkillUpdateDto;
import edu.csu.campusloop.query.SkillQuery;
import edu.csu.campusloop.service.SkillService;
import edu.csu.campusloop.vo.SkillDetail;
import edu.csu.campusloop.vo.SkillSummary;
import edu.csu.campusloop.vo.SkillView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skill")
public class SkillController {
    private final SkillService skills;

    public SkillController(SkillService skills) {
        this.skills = skills;
    }

    /** API-016：发布技能。 */
    @PostMapping("/publish")
    public Result<SkillView> publish(@Valid @RequestBody SkillPublishDto input) {
        return skills.publish(input);
    }

    /** API-017：开放技能分页检索，公开接口。 */
    @GetMapping("/list")
    public Result<Page<SkillSummary>> list(SkillQuery query) {
        return skills.list(query);
    }

    /** API-018：技能详情，需登录。 */
    @GetMapping("/detail")
    public Result<SkillDetail> detail(@Valid SkillIdDto input) {
        return skills.detail(input);
    }

    /** API-068：本人技能更新、重开或关闭。 */
    @PostMapping("/update")
    public Result<SkillView> update(@Valid @RequestBody SkillUpdateDto input) {
        return skills.update(input);
    }

    /** API-069：本人技能关闭。 */
    @PostMapping("/close")
    public Result<SkillView> close(@Valid @RequestBody SkillIdDto input) {
        return skills.close(input);
    }
}
