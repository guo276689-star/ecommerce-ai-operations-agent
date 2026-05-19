package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("reports")
public class Report {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("file_id")
    private Long fileId;

    @TableField("user_id")
    private Long userId;

    private String content;

    @TableField("date_from")
    private LocalDate dateFrom;

    @TableField("date_to")
    private LocalDate dateTo;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
