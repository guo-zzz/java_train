package edu.csu.campusloop.service.impl;

import edu.csu.campusloop.common.BizException;
import edu.csu.campusloop.common.FileTokens;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.ResultCode;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.common.Statuses;
import edu.csu.campusloop.common.UserContext;
import edu.csu.campusloop.dto.VerifyTokenDto;
import edu.csu.campusloop.mapper.DonationMapper;
import edu.csu.campusloop.service.DonationCertificateService;
import edu.csu.campusloop.service.FileStorageService;
import edu.csu.campusloop.service.FileStorageService.Download;
import edu.csu.campusloop.util.HashUtil;
import edu.csu.campusloop.vo.DonationVerifyView;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class DonationCertificateServiceImpl implements DonationCertificateService {
    private final DonationMapper donations;
    private final FileStorageService storage;
    private final FileTokens tokens;

    public DonationCertificateServiceImpl(DonationMapper donations, FileStorageService storage, FileTokens tokens) {
        this.donations = donations;
        this.storage = storage;
        this.tokens = tokens;
    }

    @Override
    public Download certificate(Integer id) {
        var donation = donations.findById(id);
        BizException.isTrue(donation != null, ResultCode.NOT_FOUND);
        var user = UserContext.require();
        BizException.isTrue(user.role() == Role.ADMIN || user.userId().equals(donation.donorId) ||
                user.role() == Role.CLUB && donation.clubId.equals(user.clubId()), ResultCode.FORBIDDEN);
        BizException.isTrue(donation.status == Statuses.Donation.RECEIVED.code(), ResultCode.CERTIFICATE_UNAVAILABLE);
        BizException.isTrue(donation.certificateStatus != Statuses.Certificate.FAILED.code(), ResultCode.FILE_GEN_FAIL);
        BizException.isTrue(donation.certificateStatus == Statuses.Certificate.AVAILABLE.code() &&
                donation.certificatePath != null && donation.certificateNo != null, ResultCode.CERTIFICATE_UNAVAILABLE);
        String path = donation.certificatePath.replace('\\', '/');
        String relative = path.startsWith("certificate/") ? path : "certificate/" + path;
        try {
            return new Download(storage.load(relative),
                    "certificate-" + donation.certificateNo.replaceAll("[^A-Za-z0-9_-]", "") + ".pdf",
                    MediaType.APPLICATION_PDF, false);
        } catch (BizException unavailable) {
            throw new BizException(ResultCode.FILE_GEN_FAIL);
        }
    }

    @Override
    public Result<DonationVerifyView> verify(VerifyTokenDto input) {
        String code = input.token();
        String number = input.certificateNo();
        BizException.isTrue((code != null && !code.isBlank()) ^ (number != null && !number.isBlank()),
                ResultCode.PARAM_ERROR);
        if (number != null && !number.isBlank()) {
            var donation = donations.findReceivedByCertificateNo(number);
            BizException.isTrue(donation != null, ResultCode.CERTIFICATE_UNAVAILABLE);
            return Result.ok(new DonationVerifyView(true, donation.certificateNo));
        }
        int separator = code.indexOf('.');
        var donation = separator > 0 ? donations.findReceivedByCertificateNo(code.substring(0, separator))
                : donations.findReceivedByCertificateHash(HashUtil.sha256(code));
        BizException.isTrue(donation != null && tokens.matchesCertificate(donation.id, donation.certificateNo,
                donation.certificateTokenHash, code), ResultCode.CERTIFICATE_UNAVAILABLE);
        return Result.ok(new DonationVerifyView(true, donation.certificateNo));
    }
}
