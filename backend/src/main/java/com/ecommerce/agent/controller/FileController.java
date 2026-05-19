package com.ecommerce.agent.controller;

import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.FileUploadResponse;
import com.ecommerce.agent.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @PostMapping("/upload")
    public ApiResponse<FileUploadResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("shopId") Long shopId) {
        return ApiResponse.ok(fileService.upload(file, shopId, com.ecommerce.agent.shop.DataKind.OWN_ORDERS));
    }

    @PostMapping("/{fileId}/sync-orders")
    public ApiResponse<Void> syncOrders(@PathVariable Long fileId) {
        fileService.syncOrdersForFile(fileId);
        return ApiResponse.ok(null);
    }
}
