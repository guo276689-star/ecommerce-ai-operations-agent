package com.ecommerce.agent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateOrderRequest {

    @NotBlank(message = "productId 不能为空")
    private String productId;
}
