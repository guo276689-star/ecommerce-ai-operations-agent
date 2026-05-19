package com.ecommerce.agent.dto;

import lombok.Data;

@Data
public class ReportGenerateRequest {
    private Long fileId;
    private String dateFrom;
    private String dateTo;
}
