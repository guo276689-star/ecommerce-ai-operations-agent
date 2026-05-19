package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("daily_reports")
public class DailyReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private LocalDate reportDate;
    private String content;
    private LocalDateTime createdAt;
}
