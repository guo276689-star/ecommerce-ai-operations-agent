package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.service.UserProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserProfileService userProfileService;

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        Long userId = UserContext.getUserId();
        return ApiResponse.ok(userProfileService.getUserInfo(userId));
    }
}
