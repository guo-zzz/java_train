package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DemandIdDto;
import edu.csu.campusloop.dto.DemandPublishDto;
import edu.csu.campusloop.dto.DemandRespondDto;
import edu.csu.campusloop.dto.DemandUpdateDto;
import edu.csu.campusloop.dto.DemandWithdrawDto;
import edu.csu.campusloop.query.DemandQuery;
import edu.csu.campusloop.query.HotQuery;
import edu.csu.campusloop.vo.DemandSummary;
import edu.csu.campusloop.vo.DemandView;
import edu.csu.campusloop.vo.HotDemandView;
import edu.csu.campusloop.vo.MatchView;
import java.util.List;

public interface DemandService {
    Result<DemandSummary> publish(DemandPublishDto input);

    Result<DemandSummary> update(DemandUpdateDto input);

    Result<DemandSummary> withdraw(DemandWithdrawDto input);

    Result<Page<DemandSummary>> list(DemandQuery query);

    Result<DemandView> detail(DemandIdDto input);

    Result<List<HotDemandView>> hot(HotQuery query);

    Result<MatchView> respond(DemandRespondDto input);
}
