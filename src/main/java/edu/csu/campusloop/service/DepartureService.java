package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DepartureCloseDto;
import edu.csu.campusloop.dto.DepartureIdDto;
import edu.csu.campusloop.dto.DepartureSaveDto;
import edu.csu.campusloop.query.DepartureQuery;
import edu.csu.campusloop.vo.DepartureSummary;
import edu.csu.campusloop.vo.DepartureView;

public interface DepartureService {
    Result<DepartureSummary> save(DepartureSaveDto input);

    Result<Page<DepartureSummary>> my(DepartureQuery query);

    Result<DepartureView> detail(DepartureIdDto input);

    Result<DepartureSummary> close(DepartureCloseDto input);
}
