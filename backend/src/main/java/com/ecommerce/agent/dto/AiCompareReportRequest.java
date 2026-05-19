package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class AiCompareReportRequest {

    private Map<String, Object> retrieval;
}
