package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("plan_products")
public class PlanProduct {

    @TableId
    private String productId;
    private String productType;
    private String title;
    private Integer priceFen;
    private Integer credits;
    private Integer proDays;
    private Integer dailyFreeBonus;
    private Boolean enabled;
    private Integer sortOrder;
}
