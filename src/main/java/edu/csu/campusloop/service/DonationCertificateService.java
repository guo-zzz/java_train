package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.VerifyTokenDto;
import edu.csu.campusloop.service.FileStorageService.Download;
import edu.csu.campusloop.vo.DonationVerifyView;

public interface DonationCertificateService {
    Download certificate(Integer id);
    Result<DonationVerifyView> verify(VerifyTokenDto input);
}
