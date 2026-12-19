package edu.csu.campusloop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public record ItemUpdateDto(
    @NotNull @Positive Integer itemId,
    @NotBlank @Size(min = 4, max = 40) String title,
    @NotNull @Positive Integer categoryId,
    @Positive Integer courseId,
    @NotBlank @Size(max = 120) String specKey,
    @NotBlank @Size(max = 32) String conditionLevel,
    @NotBlank @Size(max = 16) String tradeMode,
    @NotBlank @Size(max = 32) String campus,
    List<MultipartFile> images,
    List<@Positive Integer> keepImageIds,
    @Size(max = 200) String expectItem,
    BigDecimal price,
    @Size(max = 100) String tradePlace,
    @Size(max = 500) String description,
    @Positive Integer templateId
) {
}
