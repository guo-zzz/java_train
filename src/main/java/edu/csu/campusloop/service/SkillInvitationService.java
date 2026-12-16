package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.InviteFinishDto;
import edu.csu.campusloop.dto.InviteRespondDto;
import edu.csu.campusloop.dto.SkillInviteDto;
import edu.csu.campusloop.query.InvitationListQuery;
import edu.csu.campusloop.vo.InvitationView;

public interface SkillInvitationService {
    /** API-019：发起技能邀约。 */
    Result<InvitationView> invite(SkillInviteDto input);

    /** API-070：本人相关邀约分页。 */
    Result<Page<InvitationView>> list(InvitationListQuery query);

    /** API-071：接受、拒绝或撤销邀约。 */
    Result<InvitationView> respond(InviteRespondDto input);

    /** API-072：双方确认完成并计分。 */
    Result<InvitationView> finish(InviteFinishDto input);
}
