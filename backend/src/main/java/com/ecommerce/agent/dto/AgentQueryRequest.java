package com.ecommerce.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AgentQueryRequest {

    @NotNull
    private Long fileId;

    @NotBlank
    private String question;
}
