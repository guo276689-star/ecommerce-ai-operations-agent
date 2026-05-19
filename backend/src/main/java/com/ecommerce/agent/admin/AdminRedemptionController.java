package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.admin.CreateRedemptionBatchRequest;
import com.ecommerce.agent.service.RedemptionCodeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/redemption-codes")
@RequiredArgsConstructor
public class AdminRedemptionController {

    private final RedemptionCodeService redemptionCodeService;

    @PostMapping("/batch")
    public ApiResponse<Map<String, Object>> createBatch(
            @Valid @RequestBody CreateRedemptionBatchRequest request) {
        return ApiResponse.ok(redemptionCodeService.createBatch(
                request.getCredits(), request.getCount(), request.getValidDays(), request.getRemark()));
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(redemptionCodeService.listBatches(page, size));
    }

    @PostMapping("/{id}/revoke")
    public ApiResponse<Void> revoke(@PathVariable Long id) {
        redemptionCodeService.revoke(id);
        return ApiResponse.ok(null);
    }
}
