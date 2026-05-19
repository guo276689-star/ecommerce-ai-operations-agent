package com.ecommerce.agent.dto.admin;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RedeemCodeRequest {

    @NotBlank
    private String code;
}
