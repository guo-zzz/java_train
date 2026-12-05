package edu.csu.campusloop.query;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record EvidenceQuery(@NotNull @Positive Integer reportId, @Positive Integer sessionId) {
}
