package com.ecommerce.agent.dto.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductUpsertRequest {

    @NotBlank
    private String productId;

    @NotBlank
    private String productType;

    @NotBlank
    private String title;

    @NotNull
    @Min(1)
    private Integer priceFen;

    private Integer credits;
    private Integer proDays;
    private Integer dailyFreeBonus;
    private Boolean enabled;
    private Integer sortOrder;
}
