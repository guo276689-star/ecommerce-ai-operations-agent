package com.ecommerce.agent.dto.compare;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CompareAgentQueryRequest {

    @NotNull
    private Long ownShopId;

    @NotNull
    private Long competitorShopId;

    @NotBlank
    private String question;
}
