package com.ecommerce.agent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("analysis_results")
public class AnalysisResult {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("file_id")
    private Long fileId;

    private String summary;

    @TableField("metrics_json")
    private String metricsJson;

    @TableField("suggestions_json")
    private String suggestionsJson;

    @TableField("chart_data_json")
    private String chartDataJson;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
