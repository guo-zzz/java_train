package edu.csu.campusloop.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public record DemandUpdateDto(
    @NotNull @Positive Integer demandId,
    @NotNull @Min(0) @Max(1) Integer demandType,
    @Positive Integer courseId,
    @NotNull @Positive Integer categoryId,
    @NotBlank @Size(min = 4, max = 40) String title,
    @NotBlank @Size(max = 120) String specKey,
    BigDecimal budgetMin,
    BigDecimal budgetMax,
    @NotBlank @Size(max = 32) String campus,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") @NotNull LocalDateTime deadline,
    @Size(max = 255) String accessoryHint,
    @Size(max = 500) String description,
    @JsonAlias("confirmDuplicate") Boolean confirmSimilar
) {
}
