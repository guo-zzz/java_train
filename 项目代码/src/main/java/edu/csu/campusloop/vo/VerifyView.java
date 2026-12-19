package edu.csu.campusloop.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VerifyView(Integer orderId, Integer orderStatus, Boolean myVerified, Boolean allVerified,
                         Boolean valid, String certificateNo) {
}
