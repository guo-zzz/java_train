package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.InviteFinishDto;
import edu.csu.campusloop.dto.InviteRespondDto;
import edu.csu.campusloop.dto.SkillInviteDto;
import edu.csu.campusloop.query.InvitationListQuery;
import edu.csu.campusloop.service.SkillInvitationService;
import edu.csu.campusloop.vo.InvitationView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/skill")
public class SkillInvitationController {
    private final SkillInvitationService invitations;

    public SkillInvitationController(SkillInvitationService invitations) {
        this.invitations = invitations;
    }

    /** API-019：发起技能邀约。 */
    @PostMapping("/invite")
    public Result<InvitationView> invite(@Valid @RequestBody SkillInviteDto input) {
        return invitations.invite(input);
    }

    /** API-070：本人相关邀约分页。 */
    @GetMapping("/invitation/list")
    public Result<Page<InvitationView>> list(InvitationListQuery query) {
        return invitations.list(query);
    }

    /** API-071：接受、拒绝或撤销邀约。 */
    @PostMapping("/invitation/respond")
    public Result<InvitationView> respond(@Valid @RequestBody InviteRespondDto input) {
        return invitations.respond(input);
    }

    /** API-072：双方确认完成。 */
    @PostMapping("/invitation/finish")
    public Result<InvitationView> finish(@Valid @RequestBody InviteFinishDto input) {
        return invitations.finish(input);
    }
}
