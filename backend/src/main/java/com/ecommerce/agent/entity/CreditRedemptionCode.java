package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("credit_redemption_codes")
public class CreditRedemptionCode {

    public static final String STATUS_UNUSED = "UNUSED";
    public static final String STATUS_USED = "USED";
    public static final String STATUS_REVOKED = "REVOKED";

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private Integer credits;
    private String batchNo;
    private String status;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private Long redeemedBy;
    private LocalDateTime redeemedAt;
    private Long createdBy;
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
