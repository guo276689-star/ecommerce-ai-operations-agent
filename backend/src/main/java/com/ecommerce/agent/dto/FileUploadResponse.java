package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class FileUploadResponse {

    private Long fileId;
    private String fileName;
    private LocalDateTime uploadedAt;
}
