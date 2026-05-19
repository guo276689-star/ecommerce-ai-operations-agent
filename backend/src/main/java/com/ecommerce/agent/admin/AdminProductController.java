package com.ecommerce.agent.admin;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.admin.ProductUpsertRequest;
import com.ecommerce.agent.service.AdminProductService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final AdminProductService adminProductService;

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list() {
        return ApiResponse.ok(adminProductService.listAll());
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@Valid @RequestBody ProductUpsertRequest request) {
        return ApiResponse.ok(adminProductService.create(request));
    }

    @PutMapping("/{productId}")
    public ApiResponse<Map<String, Object>> update(@PathVariable String productId,
                                                   @Valid @RequestBody ProductUpsertRequest request) {
        return ApiResponse.ok(adminProductService.update(productId, request));
    }

    @PostMapping("/{productId}/enabled")
    public ApiResponse<Void> setEnabled(@PathVariable String productId,
                                        @RequestParam boolean enabled) {
        adminProductService.setEnabled(productId, enabled);
        return ApiResponse.ok(null);
    }
}
