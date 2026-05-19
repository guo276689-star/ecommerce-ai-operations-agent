package com.ecommerce.agent.dto.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class GrantProRequest {

    @NotNull
    @Min(1)
    private Integer days;

    private Integer giftCredits;
}
