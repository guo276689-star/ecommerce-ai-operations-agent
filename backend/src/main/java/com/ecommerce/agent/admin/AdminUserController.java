package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.admin.AdjustCreditsRequest;
import com.ecommerce.agent.dto.admin.GrantProRequest;
import com.ecommerce.agent.dto.admin.ResetPasswordRequest;
import com.ecommerce.agent.dto.admin.UpdateUserStatusRequest;
import com.ecommerce.agent.service.AdminUserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String plan,
            @RequestParam(required = false) String status) {
        return ApiResponse.ok(adminUserService.listUsers(page, size, keyword, plan, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(adminUserService.getUserDetail(id));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id,
                                          @Valid @RequestBody UpdateUserStatusRequest request) {
        adminUserService.updateStatus(id, request.getStatus());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/credits")
    public ApiResponse<Map<String, Object>> adjustCredits(@PathVariable Long id,
                                                          @Valid @RequestBody AdjustCreditsRequest request) {
        int balance = adminUserService.adjustCredits(id, request.getDelta(),
                request.getRemark() != null ? request.getRemark() : "管理员调账");
        return ApiResponse.ok(Map.of("balance", balance));
    }

    @PostMapping("/{id}/pro")
    public ApiResponse<Void> grantPro(@PathVariable Long id,
                                      @Valid @RequestBody GrantProRequest request) {
        adminUserService.grantPro(id, request.getDays(), request.getGiftCredits());
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody ResetPasswordRequest request) {
        adminUserService.resetPassword(id, request.getNewPassword());
        return ApiResponse.ok(null);
    }
}
