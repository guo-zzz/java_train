package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ReportClaimDto;
import edu.csu.campusloop.dto.ReportHandleDto;
import edu.csu.campusloop.dto.ReportSubmitDto;
import edu.csu.campusloop.query.EvidenceQuery;
import edu.csu.campusloop.query.ReportListQuery;
import edu.csu.campusloop.vo.EvidenceView;
import edu.csu.campusloop.vo.ReportSummary;
import java.util.List;

/**
 * F12 举报链路：提交（API-079）、列表（API-046）、认领（API-119）、证据授权（API-080）、处置（API-047）。
 */
public interface ReportService {
    Result<ReportSummary> submit(ReportSubmitDto input);

    Result<Page<ReportSummary>> list(ReportListQuery query);

    Result<ReportSummary> claim(ReportClaimDto input);

    Result<List<EvidenceView>> evidence(EvidenceQuery query);

    Result<ReportSummary> handle(ReportHandleDto input);
}
