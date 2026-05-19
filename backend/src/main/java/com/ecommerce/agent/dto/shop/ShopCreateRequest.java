package com.ecommerce.agent.dto.shop;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ShopCreateRequest {

    @NotBlank
    private String name;

    private String platform;

    @NotNull
    private String profileType;

    private String note;
}
