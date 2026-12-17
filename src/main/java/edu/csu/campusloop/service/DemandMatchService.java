package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.query.MatchQuery;
import edu.csu.campusloop.vo.MatchView;

public interface DemandMatchService {
    Result<Page<MatchView>> matches(MatchQuery query);
}
