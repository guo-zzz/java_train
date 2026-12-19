package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.LoginDto;
import edu.csu.campusloop.dto.RegisterDto;
import edu.csu.campusloop.dto.SendCodeDto;
import edu.csu.campusloop.dto.SubmitVerifyDto;
import edu.csu.campusloop.vo.LoginView;
import edu.csu.campusloop.vo.RegisterView;
import edu.csu.campusloop.vo.VerifyStatusView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {
    Result<LoginView> login(LoginDto input, HttpServletRequest request);
    Result<Boolean> logout(HttpServletRequest request, HttpServletResponse response);
    Result<Boolean> sendCode(SendCodeDto input, String remoteAddress);
    Result<RegisterView> register(RegisterDto input);
    Result<VerifyStatusView> submitVerify(SubmitVerifyDto input);
}
