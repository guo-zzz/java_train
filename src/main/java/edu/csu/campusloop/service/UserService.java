package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ChangePwdDto;
import edu.csu.campusloop.dto.ProfileUpdateDto;
import edu.csu.campusloop.vo.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {
    Result<Boolean> changePassword(ChangePwdDto input, HttpServletRequest request);

    Result<ProfileView> updateProfile(ProfileUpdateDto input);

    /** 上传并保存本人头像，返回最新的个人资料。 */
    Result<ProfileView> uploadAvatar(MultipartFile file);
}
