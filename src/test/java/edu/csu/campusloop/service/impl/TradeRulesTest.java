package edu.csu.campusloop.service.impl;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TradeRulesTest {
    private final LocalDateTime start = LocalDateTime.of(2026, 12, 16, 8, 0);

    @Test
    void actualAwardWindow() {
        assertTrue(ReviewServiceImpl.eligible(null, start));
        assertFalse(ReviewServiceImpl.eligible(start, start.plusHours(168).minusSeconds(1)));
        assertTrue(ReviewServiceImpl.eligible(start, start.plusHours(168)));
    }

    @Test
    void halfHourSlotsOnly() {
        assertFalse(TradeSupport.validSlot(start, start));
        assertFalse(TradeSupport.validSlot(start.plusMinutes(30), start));
        assertTrue(TradeSupport.validSlot(start.withHour(9), start));
        assertTrue(TradeSupport.validSlot(start.withHour(20).withMinute(30), start));
        assertFalse(TradeSupport.validSlot(start.withHour(10).withMinute(1), start));
        assertTrue(TradeSupport.validSlot(start.withHour(21), start));
        assertFalse(TradeSupport.validSlot(start.withHour(21).withMinute(30), start));
    }
}
