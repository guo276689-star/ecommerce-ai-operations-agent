package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.shop.ShopCreateRequest;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.service.ShopProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/shops")
@RequiredArgsConstructor
public class ShopController {

    private final ShopProfileService shopProfileService;
    private final com.ecommerce.agent.service.FileService fileService;

    @GetMapping
    public ApiResponse<List<ShopProfile>> list(@RequestParam(required = false) String type) {
        return ApiResponse.ok(shopProfileService.list(type));
    }

    @PostMapping
    public ApiResponse<ShopProfile> create(@Valid @RequestBody ShopCreateRequest request) {
        return ApiResponse.ok(shopProfileService.create(request));
    }

    /** 创建竞品档案并必须附带合规竞品 CSV */
    @PostMapping("/competitor")
    public ApiResponse<Map<String, Object>> createCompetitor(
            @RequestParam("name") String name,
            @RequestParam(value = "platform", required = false) String platform,
            @RequestParam(value = "note", required = false) String note,
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(fileService.createCompetitorShopWithCsv(name, platform, note, file));
    }

    @PutMapping("/{id}")
    public ApiResponse<ShopProfile> update(@PathVariable Long id, @RequestBody ShopCreateRequest request) {
        return ApiResponse.ok(shopProfileService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        shopProfileService.delete(id);
        return ApiResponse.ok(null);
    }
}
