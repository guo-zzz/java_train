package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ChangePwdDto;
import edu.csu.campusloop.dto.ProfileUpdateDto;
import edu.csu.campusloop.vo.ProfileView;
import jakarta.servlet.http.HttpServletRequest;

public interface UserService {
    Result<Boolean> changePassword(ChangePwdDto input, HttpServletRequest request);

    Result<ProfileView> updateProfile(ProfileUpdateDto input);
}
