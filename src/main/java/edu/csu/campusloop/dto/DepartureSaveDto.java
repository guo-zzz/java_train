package edu.csu.campusloop.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

public record DepartureSaveDto(
    @Positive Integer listId,
    @NotBlank @Size(max = 100) String name,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") @NotNull LocalDateTime deadline,
    @Positive Integer clubId,
    @Size(max = 100) List<@Positive Integer> itemIds,
    Boolean authorized,
    @Valid @Size(max = 100) List<@Valid DepartureItemSaveDto> items
) {
    /** 兼容旧请求和逐件请求至少提交一种物品选择方式。 */
    @AssertTrue(message = "itemIds 与 items 至少提交一项")
    public boolean hasSelection() {
        return (itemIds != null && !itemIds.isEmpty()) || (items != null && !items.isEmpty());
    }
}
