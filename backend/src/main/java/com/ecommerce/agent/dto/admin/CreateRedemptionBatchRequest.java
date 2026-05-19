package com.ecommerce.agent.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateRedemptionBatchRequest {

    @NotNull
    @Min(1)
    private Integer credits;

    @NotNull
    @Min(1)
    @Max(500)
    private Integer count;

    private Integer validDays;
    private String remark;
}
