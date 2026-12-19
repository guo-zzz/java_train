package edu.csu.campusloop.vo;

public record DonationAuditView(
    Integer donationId,
    Integer status,
    String auditRemark
) {
}
