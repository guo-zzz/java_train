package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.List;

public record ItemDetail(Integer itemId, String title, Integer categoryId, Integer courseId, String specKey,
                         String conditionLevel, String tradeMode, @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
                         String expectItem, String campus, String tradePlace, String description, List<String> images,
                         Integer status, String publisherAlias, String creditLevel) {
}
