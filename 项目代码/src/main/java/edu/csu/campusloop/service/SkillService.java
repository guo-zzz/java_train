package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.SkillIdDto;
import edu.csu.campusloop.dto.SkillPublishDto;
import edu.csu.campusloop.dto.SkillUpdateDto;
import edu.csu.campusloop.query.SkillQuery;
import edu.csu.campusloop.vo.SkillDetail;
import edu.csu.campusloop.vo.SkillSummary;
import edu.csu.campusloop.vo.SkillView;

public interface SkillService {
    /** API-016：发布技能。 */
    Result<SkillView> publish(SkillPublishDto input);

    /** API-017：开放技能分页检索。 */
    Result<Page<SkillSummary>> list(SkillQuery query);

    /** API-018：技能详情。 */
    Result<SkillDetail> detail(SkillIdDto input);

    /** API-068：本人技能更新、重开或关闭。 */
    Result<SkillView> update(SkillUpdateDto input);

    /** API-069：本人技能关闭。 */
    Result<SkillView> close(SkillIdDto input);
}
