package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ChangePwdDto;
import edu.csu.campusloop.dto.ProfileUpdateDto;
import edu.csu.campusloop.query.PageQuery;
import edu.csu.campusloop.service.ProfileService;
import edu.csu.campusloop.service.UserService;
import edu.csu.campusloop.vo.CreditLogView;
import edu.csu.campusloop.vo.ProfileView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * F01 剩余接口与 F13 个人中心共用同一前缀 /api/user。
 * 详细设计第四章把 profile、credit 画在 ProfileController 名下，第六章又把 API-052—055 整组归给 UserController，
 * 两个类都声明 /api/user/profile 会 Ambiguous mapping 启动失败，因此这里只保留一个 Controller 承载四条路由。
 */
@RestController
@RequestMapping("/api/user")
public class UserController {
    private final ProfileService profiles;
    private final UserService users;

    public UserController(ProfileService profiles, UserService users) {
        this.profiles = profiles;
        this.users = users;
    }

    @GetMapping("/profile")
    public Result<ProfileView> profile() {
        return profiles.profile();
    }

    @GetMapping("/credit")
    public Result<Page<CreditLogView>> credit(PageQuery query) {
        return profiles.credit(query);
    }

    @PostMapping("/password")
    public Result<Boolean> password(@Valid @RequestBody ChangePwdDto input, HttpServletRequest request) {
        return users.changePassword(input, request);
    }

    @PostMapping("/profile/update")
    public Result<ProfileView> updateProfile(@Valid @RequestBody ProfileUpdateDto input) {
        return users.updateProfile(input);
    }

    /** 上传本人头像（JPG/PNG/WebP，单张 ≤2 MB），成功后返回最新资料。 */
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ProfileView> avatar(@RequestParam("file") MultipartFile file) {
        return users.uploadAvatar(file);
    }
}
