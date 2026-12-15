package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.DonationApplyDto;
import edu.csu.campusloop.dto.DonationAuditDto;
import edu.csu.campusloop.dto.DonationCancelDto;
import edu.csu.campusloop.dto.DonationReceiveDto;
import edu.csu.campusloop.query.DonationListQuery;
import edu.csu.campusloop.vo.DonationAuditView;
import edu.csu.campusloop.vo.DonationSummary;

/** F05 闲置快捐：API-020/021/022、073、074。 */
public interface DonationService {
    Result<DonationSummary> apply(DonationApplyDto input);

    Result<Page<DonationSummary>> list(DonationListQuery query);

    Result<DonationAuditView> audit(DonationAuditDto input);

    Result<DonationSummary> receive(DonationReceiveDto input);

    Result<DonationSummary> cancel(DonationCancelDto input);
}
