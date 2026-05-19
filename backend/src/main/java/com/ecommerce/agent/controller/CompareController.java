package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.compare.CompareAgentQueryRequest;
import com.ecommerce.agent.dto.compare.CompareRunRequest;
import com.ecommerce.agent.service.CompareService;
import com.ecommerce.agent.service.FileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/compare")
@RequiredArgsConstructor
public class CompareController {

    private final CompareService compareService;
    private final FileService fileService;

    @GetMapping("/readiness")
    public ApiResponse<Map<String, Object>> readiness(@RequestParam Long ownShopId) {
        return ApiResponse.ok(compareService.compareReadiness(ownShopId));
    }

    @PostMapping("/upload")
    public ApiResponse<Map<String, Object>> uploadCompetitor(
            @RequestParam("file") MultipartFile file,
            @RequestParam("shopId") Long shopId) {
        return ApiResponse.ok(fileService.uploadCompetitorSnapshot(file, shopId));
    }

    @PostMapping("/run")
    public ApiResponse<Map<String, Object>> run(@Valid @RequestBody CompareRunRequest request) {
        return ApiResponse.ok(compareService.runCompare(request));
    }

    @PostMapping("/report")
    public ApiResponse<Map<String, Object>> report(@Valid @RequestBody CompareRunRequest request) {
        return ApiResponse.ok(compareService.runFullReport(request));
    }

    @PostMapping("/agent-query")
    public ApiResponse<Map<String, Object>> agentQuery(@Valid @RequestBody CompareAgentQueryRequest request) {
        return ApiResponse.ok(compareService.agentQuery(request));
    }
}
