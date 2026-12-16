package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ActivityIdDto;
import edu.csu.campusloop.dto.ActivityJoinDto;
import edu.csu.campusloop.dto.ActivityPublishDto;
import edu.csu.campusloop.dto.ActivityUpdateDto;
import edu.csu.campusloop.query.ActivityQuery;
import edu.csu.campusloop.vo.ActivityDetail;
import edu.csu.campusloop.vo.ActivityJoinView;
import edu.csu.campusloop.vo.ActivitySummary;

public interface ActivityService {
    /** API-058：管理员或社团发布活动，初始为报名中。 */
    Result<ActivitySummary> publish(ActivityPublishDto input);

    /** API-059：公开活动分页列表。 */
    Result<Page<ActivitySummary>> list(ActivityQuery query);

    /** API-060：已认证学生报名，数据库条件更新裁决名额。 */
    Result<ActivityJoinView> join(ActivityJoinDto input);

    /** API-061：公开详情（含有效报名关联物品与本人报名状态）。 */
    Result<ActivityDetail> detail(ActivityIdDto input);

    /** API-081：管理员或所属社团编辑未结束活动。 */
    Result<ActivitySummary> update(ActivityUpdateDto input);

    /** API-082：管理员或所属社团结束未结束活动。 */
    Result<ActivitySummary> end(ActivityIdDto input);
}
