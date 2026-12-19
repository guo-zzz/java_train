package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ReviewSubmitDto;
import edu.csu.campusloop.query.ReviewQuery;
import edu.csu.campusloop.vo.ReviewPublicView;

public interface ReviewService {
    /** API-025：已完成业务参与方在完成后 7 天内评价对方；好评按 168 小时防刷窗口记分。 */
    Result<ReviewPublicView> submit(ReviewSubmitDto input);

    /** API-026：公开评价列表，只返回评分、标签、内容、评价人代号与时间。 */
    Result<Page<ReviewPublicView>> list(ReviewQuery query);
}
