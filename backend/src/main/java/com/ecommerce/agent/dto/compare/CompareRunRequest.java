package com.ecommerce.agent.dto.compare;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CompareRunRequest {

    @NotNull
    private Long ownShopId;

    @NotNull
    private Long competitorShopId;
}
