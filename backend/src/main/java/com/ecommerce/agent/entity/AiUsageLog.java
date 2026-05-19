package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_usage_logs")
public class AiUsageLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String action;
    private Long fileId;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer creditsCharged;
    private Integer estimatedCostFen;
    private LocalDateTime createdAt;
}
