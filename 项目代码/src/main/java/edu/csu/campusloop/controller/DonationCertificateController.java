package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.VerifyTokenDto;
import edu.csu.campusloop.service.DonationCertificateService;
import edu.csu.campusloop.vo.DonationVerifyView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DonationCertificateController {
    private final DonationCertificateService donations;

    public DonationCertificateController(DonationCertificateService donations) {
        this.donations = donations;
    }

    @GetMapping("/api/donation/certificate/{id}")
    public ResponseEntity<Resource> certificate(@PathVariable @Positive Integer id) {
        return donations.certificate(id).response();
    }

    @GetMapping("/api/donation/certificate/verify")
    public Result<DonationVerifyView> verify(@Valid VerifyTokenDto input) {
        return donations.verify(input);
    }
}
