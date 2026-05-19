package com.ecommerce.agent.controller;

import com.ecommerce.agent.annotation.RateLimit;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.AuthResponse;
import com.ecommerce.agent.dto.ForgotPasswordRequest;
import com.ecommerce.agent.dto.LoginRequest;
import com.ecommerce.agent.dto.RegisterRequest;
import com.ecommerce.agent.dto.ResetPasswordRequest;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.service.UserProfileService;
import com.ecommerce.agent.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final UserProfileService userProfileService;

    @RateLimit(maxRequests = 5, windowSeconds = 60)
    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(userService.register(request));
    }

    @RateLimit(maxRequests = 10, windowSeconds = 60)
    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(userService.login(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Map<String, String>> logout() {
        Long userId = UserContext.getUserId();
        if (userId != null) {
            userProfileService.evictUserCache(userId);
        }
        return ApiResponse.ok(Map.of("message", "已登出"));
    }

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/forgot-password")
    public ApiResponse<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        userService.sendResetCode(request);
        return ApiResponse.ok(Map.of("message", "如该邮箱已注册，验证码已发送"));
    }

    @RateLimit(maxRequests = 3, windowSeconds = 60)
    @PostMapping("/reset-password")
    public ApiResponse<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return ApiResponse.ok(Map.of("message", "密码已重置，请使用新密码登录"));
    }
}
