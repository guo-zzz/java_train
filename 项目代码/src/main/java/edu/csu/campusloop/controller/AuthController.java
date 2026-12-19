package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.common.RequireRole;
import edu.csu.campusloop.common.Role;
import edu.csu.campusloop.dto.LoginDto;
import edu.csu.campusloop.dto.RegisterDto;
import edu.csu.campusloop.dto.SendCodeDto;
import edu.csu.campusloop.dto.SubmitVerifyDto;
import edu.csu.campusloop.service.AuthService;
import edu.csu.campusloop.vo.LoginView;
import edu.csu.campusloop.vo.RegisterView;
import edu.csu.campusloop.vo.VerifyStatusView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/api/login")
    public Result<LoginView> login(@Valid @RequestBody LoginDto input, HttpServletRequest request) {
        return auth.login(input, request);
    }

    @PostMapping("/api/logout")
    public Result<Boolean> logout(HttpServletRequest request, HttpServletResponse response) {
        return auth.logout(request, response);
    }

    @PostMapping("/api/auth/code")
    public Result<Boolean> sendCode(@Valid @RequestBody SendCodeDto input, HttpServletRequest request) {
        return auth.sendCode(input, request.getRemoteAddr());
    }

    @PostMapping("/api/auth/register")
    public Result<RegisterView> register(@Valid @RequestBody RegisterDto input) {
        return auth.register(input);
    }

    @PostMapping("/api/auth/verify")
    @RequireRole(Role.STUDENT)
    public Result<VerifyStatusView> submitVerify(@Valid @RequestBody SubmitVerifyDto input) {
        return auth.submitVerify(input);
    }
}
