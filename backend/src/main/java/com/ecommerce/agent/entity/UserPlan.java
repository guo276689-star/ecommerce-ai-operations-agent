package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("user_plan")
public class UserPlan {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String planType;
    private Integer dailyLimit;
    private Integer usedToday;
    private LocalDate resetDate;
    private LocalDateTime expireAt;
    private Integer dailyFreeQuota;
    private LocalDateTime updatedAt;
}
