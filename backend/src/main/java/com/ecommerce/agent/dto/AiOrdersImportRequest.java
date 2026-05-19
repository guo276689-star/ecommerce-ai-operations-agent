package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiOrdersImportRequest {
    private Long fileId;
    private String filePath;
    private Long ownerUserId;
}
