package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.service.AdminLedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/ledger")
@RequiredArgsConstructor
public class AdminLedgerController {

    private final AdminLedgerService adminLedgerService;

    @GetMapping
    public ApiResponse<Map<String, Object>> search(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String bizType,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(adminLedgerService.search(page, size, userId, bizType, from, to, keyword));
    }
}
