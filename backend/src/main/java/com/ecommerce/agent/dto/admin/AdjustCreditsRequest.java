package com.ecommerce.agent.dto.admin;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AdjustCreditsRequest {

    @NotNull
    private Integer delta;
    private String remark;
}
