package com.ecommerce.agent.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentQueryRequest {
    private Long fileId;
    private String filePath;
    private String question;
}
