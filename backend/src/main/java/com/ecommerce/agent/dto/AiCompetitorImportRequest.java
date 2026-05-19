package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AiCompetitorImportRequest {

    private Long fileId;
    private String filePath;
    private Long ownerUserId;
    private Long shopId;
}
