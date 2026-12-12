package com.example.student.controller;

import com.example.student.dto.LoginDTO;
import com.example.student.dto.MiniLoginDTO;
import com.example.student.dto.PasswordDTO;
import com.example.student.security.AuthInterceptor;
import com.example.student.service.AuthService;
import com.example.student.service.MiniAuthService;
import com.example.student.vo.CaptchaVO;
import com.example.student.vo.LoginVO;
import com.example.student.vo.Result;
import com.example.student.vo.UserInfoVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final MiniAuthService miniAuthService;

    public AuthController(AuthService authService, MiniAuthService miniAuthService) {
        this.authService = authService;
        this.miniAuthService = miniAuthService;
    }

    @Operation(summary = "获取图形验证码")
    @GetMapping("/captcha")
    public Result<CaptchaVO> captcha() {
        return Result.ok(authService.captcha());
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.ok(authService.login(dto));
    }

    @Operation(summary = "小程序登录（免验证码，仅学生）")
    @PostMapping("/miniapp/login")
    public Result<LoginVO> miniLogin(@Valid @RequestBody MiniLoginDTO dto) {
        return Result.ok(miniAuthService.login(dto));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        authService.logout(AuthInterceptor.resolveToken(request));
        return Result.ok();
    }

    @Operation(summary = "当前登录用户")
    @GetMapping("/me")
    public Result<UserInfoVO> me() {
        return Result.ok(authService.currentUser());
    }

    @Operation(summary = "修改本人密码")
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordDTO dto, HttpServletRequest request) {
        authService.changePassword(dto, AuthInterceptor.resolveToken(request));
        return Result.ok();
    }
}
