package com.ecommerce.agent.dto;

public record AiReportRequest(Long fileId, String filePath, String dateFrom, String dateTo) {
}
