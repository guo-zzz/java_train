package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ItemSummary(
    Integer itemId,
    String title,
    String cover,
    String conditionLevel,
    String conditionLabel,
    String tradeMode,
    @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
    String expectItem,
    String campus,
    Integer status,
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt
) {

    /**
     * 兼容未提供成色文案的既有调用方（如离校清单的明细摘要），文案位置为 null。
     */
    public ItemSummary(Integer itemId, String title, String cover, String conditionLevel,
        String tradeMode, BigDecimal price, String expectItem, String campus, Integer status,
        LocalDateTime createdAt) {
        this(itemId, title, cover, conditionLevel, null, tradeMode, price, expectItem, campus, status, createdAt);
    }
}
