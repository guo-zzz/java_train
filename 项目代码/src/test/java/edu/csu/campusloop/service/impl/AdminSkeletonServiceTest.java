package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.*;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.mapper.DemandMapper;
import edu.csu.campusloop.entity.Demand;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminSkeletonServiceTest {
    private final DemandMapper demands = mock(DemandMapper.class);
    private final AdminDemandServiceImpl service = new AdminDemandServiceImpl(
            demands, mock(OwnershipGuard.class), mock(TradeSupport.class), mock(DemandMatching.class));

    @Test void rejectRequiresRemark() {
        var e = assertThrows(BizException.class, () -> service.audit(new DemandAuditDto(1, false, " ")));
        assertEquals(ResultCode.PARAM_ERROR, e.resultCode());
        verifyNoInteractions(demands);
    }

    @Test void cannotAuditTwice() {
        var row = new Demand();
        row.status = Statuses.Demand.OPEN.code();
        when(demands.findForUpdate(1)).thenReturn(row);
        var e = assertThrows(BizException.class, () -> service.audit(new DemandAuditDto(1, true, null)));
        assertEquals(ResultCode.INVALID_STATE, e.resultCode());
        verify(demands, never()).audit(any());
    }

    @Test void normalizedSpecs() {
        assertEquals("abc-1", edu.csu.campusloop.util.Specification.key(" ＡｂＣ-１ "));
    }
}
