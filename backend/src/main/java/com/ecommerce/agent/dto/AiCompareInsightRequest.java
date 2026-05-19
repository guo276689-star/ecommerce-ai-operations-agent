package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class AiCompareInsightRequest {

    private Map<String, Object> retrieval;
}
