package edu.csu.campusloop.service;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.*;
import edu.csu.campusloop.query.*;
import edu.csu.campusloop.vo.*;
import java.util.List;

public interface ReviewService {
    Result<Page<CreditLogView>> log(PageQuery q);

    Result<ReviewPublicView> submit(ReviewSubmitDto q);

    Result<Page<ReviewPublicView>> list(ReviewQuery q);

    Result<AppealView> appeal(AppealSubmitDto q);

    Result<Page<AppealView>> appeals(AppealListQuery q);
}
