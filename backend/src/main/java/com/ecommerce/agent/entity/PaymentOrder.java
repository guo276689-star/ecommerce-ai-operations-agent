package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("payment_orders")
public class PaymentOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private String productType;
    private String productId;
    private Integer amountFen;
    private Integer creditsGranted;
    private String status;
    private String wxPrepayId;
    private String wxTransactionId;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}
