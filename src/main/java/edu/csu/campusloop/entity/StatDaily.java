package edu.csu.campusloop.entity;

import java.time.LocalDate;

public class StatDaily extends BaseEntity {
    public LocalDate statDate;
    public String campus;
    public String dimension;
    public String dimensionKey;
    public Integer publishCount;
    public Integer completeCount;
    public Integer donationCount;
    public Integer breachCount;
    public Integer demandCount;
    public Integer respondedCount;
    public Long responseSecondsSum;
    public Integer appointmentCount;
    public Integer appointmentCompleteCount;
}
