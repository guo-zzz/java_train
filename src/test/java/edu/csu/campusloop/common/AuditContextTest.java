package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AuditContextTest {
    @AfterEach
    void clear() {
        AuditContext.take();
    }

    @Test
    void detailIsAppendedToSummary() {
        AuditContext.change(17, 0, 2, null, "  离校提前  ");
        AuditContext.Change change = AuditContext.take();
        assertEquals("before=0, after=2, reason=0, detail=离校提前", change.summary());
    }

    @Test
    void blankDetailKeepsOriginalSummary() {
        AuditContext.change(17, 0, 2, null, "   ");
        assertEquals("before=0, after=2, reason=0", AuditContext.take().summary());
        assertNull(AuditContext.take());
    }

    @Test
    void fourArgOverloadKeepsOriginalFormat() {
        AuditContext.change(1, 2, 3, ResultCode.PARAM_ERROR);
        assertEquals("before=2, after=3, reason=1001", AuditContext.take().summary());
    }
}
