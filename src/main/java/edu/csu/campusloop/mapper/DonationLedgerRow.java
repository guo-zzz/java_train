package edu.csu.campusloop.mapper;

import java.time.LocalDateTime;

public record DonationLedgerRow(Integer id, String itemTitle, String clubName, String certificateNo,
                                String warehouseRef, LocalDateTime receivedAt) {
}
