package edu.csu.campusloop.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.dto.AppealAuditDto;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.dto.MarketExcludeDto;
import edu.csu.campusloop.query.PageQuery;
import org.junit.jupiter.api.Test;

/** 预留接口骨架：参数通过后明确返回“待成员接入”，不伪造成功结果。 */
class AdminSkeletonServiceTest {
    private final AdminAppealServiceImpl appeals = new AdminAppealServiceImpl();
    private final AdminDemandServiceImpl demands = new AdminDemandServiceImpl();
    private final AdminMarketServiceImpl market = new AdminMarketServiceImpl();

    @Test
    void validAppealAuditReportsPendingIntegration() {
        BizException error = assertThrows(BizException.class,
                () -> appeals.audit(new AppealAuditDto(1, true, "同意")));
        assertEquals(ResultCode.DEPENDENCY_DOWN, error.resultCode());
        assertEquals("积分申诉复核服务待成员2接入，暂不可用", error.getMessage());
    }

    @Test
    void demandPendingReportsPendingIntegration() {
        BizException error = assertThrows(BizException.class, () -> demands.pending(new PageQuery()));
        assertEquals(ResultCode.DEPENDENCY_DOWN, error.resultCode());
        assertEquals("求物审核列表服务待成员3接入，暂不可用", error.getMessage());
    }

    @Test
    void demandRejectRequiresRemarkBeforeIntegrationCheck() {
        BizException blank = assertThrows(BizException.class,
                () -> demands.audit(new DemandAuditDto(1, false, "  ")));
        assertEquals(ResultCode.PARAM_ERROR, blank.resultCode());

        BizException pending = assertThrows(BizException.class,
                () -> demands.audit(new DemandAuditDto(1, false, "信息不完整")));
        assertEquals(ResultCode.DEPENDENCY_DOWN, pending.resultCode());
    }

    @Test
    void demandPassAllowsEmptyRemark() {
        BizException pending = assertThrows(BizException.class,
                () -> demands.audit(new DemandAuditDto(1, true, null)));
        assertEquals(ResultCode.DEPENDENCY_DOWN, pending.resultCode());
    }

    @Test
    void marketExcludeValidatesReasonThenReportsPendingIntegration() {
        BizException blank = assertThrows(BizException.class,
                () -> market.exclude(new MarketExcludeDto(1, "  ")));
        assertEquals(ResultCode.PARAM_ERROR, blank.resultCode());

        BizException pending = assertThrows(BizException.class,
                () -> market.exclude(new MarketExcludeDto(1, "核查确认价格异常")));
        assertEquals(ResultCode.DEPENDENCY_DOWN, pending.resultCode());
    }
}
