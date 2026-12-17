package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.csu.campusloop.dto.AppealAuditDto;
import edu.csu.campusloop.dto.DemandAuditDto;
import edu.csu.campusloop.dto.MarketExcludeDto;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

/** 四个预留后台接口的 DTO 参数校验规则（Bean Validation）。 */
class AdminSkeletonDtoValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void appealAuditRequiresPositiveIdAndPassAndBoundsResult() {
        assertFalse(validator.validate(new AppealAuditDto(null, true, null)).isEmpty());
        assertFalse(validator.validate(new AppealAuditDto(0, true, null)).isEmpty());
        assertFalse(validator.validate(new AppealAuditDto(-1, true, null)).isEmpty());
        assertFalse(validator.validate(new AppealAuditDto(1, null, null)).isEmpty());
        assertFalse(validator.validate(new AppealAuditDto(1, true, "x".repeat(501))).isEmpty());
        assertTrue(validator.validate(new AppealAuditDto(1, true, null)).isEmpty());
        assertTrue(validator.validate(new AppealAuditDto(1, false, "复核说明")).isEmpty());
    }

    @Test
    void demandAuditRequiresPositiveIdAndPassAndBoundsRemark() {
        assertFalse(validator.validate(new DemandAuditDto(null, true, null)).isEmpty());
        assertFalse(validator.validate(new DemandAuditDto(0, true, null)).isEmpty());
        assertFalse(validator.validate(new DemandAuditDto(1, null, null)).isEmpty());
        assertFalse(validator.validate(new DemandAuditDto(1, false, "x".repeat(256))).isEmpty());
        assertTrue(validator.validate(new DemandAuditDto(1, true, null)).isEmpty());
        assertTrue(validator.validate(new DemandAuditDto(1, false, "信息不完整")).isEmpty());
    }

    @Test
    void marketExcludeRequiresPositiveOrderIdAndNonBlankReason() {
        assertFalse(validator.validate(new MarketExcludeDto(null, "异常价格")).isEmpty());
        assertFalse(validator.validate(new MarketExcludeDto(0, "异常价格")).isEmpty());
        assertFalse(validator.validate(new MarketExcludeDto(1, null)).isEmpty());
        assertFalse(validator.validate(new MarketExcludeDto(1, "   ")).isEmpty());
        assertFalse(validator.validate(new MarketExcludeDto(1, "x".repeat(256))).isEmpty());
        assertTrue(validator.validate(new MarketExcludeDto(1, "核查确认价格异常")).isEmpty());
    }
}
