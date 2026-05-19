package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("subscriptions")
public class Subscription {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String planCode;
    private LocalDateTime startAt;
    private LocalDateTime expireAt;
    private String orderNo;
    private LocalDateTime createdAt;
}
