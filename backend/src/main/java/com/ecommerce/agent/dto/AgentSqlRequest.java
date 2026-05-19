package com.ecommerce.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AgentSqlRequest {

    @NotBlank
    private String question;

    /** 当前分析页文件 ID，SQL 仅查该文件同步后的 orders */
    private Long fileId;
}
