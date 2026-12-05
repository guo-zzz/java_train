package edu.csu.campusloop.dto;

import jakarta.validation.constraints.Size;

public record VerifyTokenDto(@Size(max = 255) String token, @Size(max = 40) String certificateNo) {

    @Override
    public String toString() {
        return "VerifyTokenDto";
    }
}
