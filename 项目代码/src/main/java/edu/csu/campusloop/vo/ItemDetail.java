package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;

public record ItemDetail(Integer itemId, String title, Integer categoryId, Integer courseId, String specKey,
                         String conditionLevel, String conditionLabel, String tradeMode, @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
                         String expectItem, String campus, String tradePlace, String description, List<String> images,
                         List<Integer> imageIds, boolean favorited, Integer status, String publisherAlias, String creditLevel,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String auditRemark,
                         boolean mine, String publisherCampus, boolean publisherVerified, Integer publisherActiveItems) {
}
