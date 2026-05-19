package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.dto.AiReportRequest;
import com.ecommerce.agent.entity.DailyReport;
import com.ecommerce.agent.entity.UploadedFile;
import com.ecommerce.agent.entity.UserPlan;
import com.ecommerce.agent.mapper.DailyReportMapper;
import com.ecommerce.agent.mapper.UploadedFileMapper;
import com.ecommerce.agent.mapper.UserPlanMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class DailyReportJobService {

    private final UserPlanMapper userPlanMapper;
    private final UploadedFileMapper uploadedFileMapper;
    private final DailyReportMapper dailyReportMapper;
    private final AiServiceClient aiServiceClient;
    private final MailNotificationService mailNotificationService;
    private final ObjectMapper objectMapper;

    public void generateDailyReportsForProUsers() {
        List<UserPlan> proPlans = userPlanMapper.selectAllProPlans();
        LocalDate yesterday = LocalDate.now().minusDays(1);
        log.info("开始为 {} 位 Pro 用户生成 {} 的自动日报", proPlans.size(), yesterday);

        for (UserPlan plan : proPlans) {
            try {
                UserContext.setUserId(plan.getUserId());
                generateForUser(plan.getUserId(), yesterday);
            } catch (Exception e) {
                log.error("用户 {} 自动日报失败: {}", plan.getUserId(), e.getMessage());
            } finally {
                UserContext.clear();
            }
        }
    }

    @Transactional
    public void generateForUser(Long userId, LocalDate reportDate) throws Exception {
        DailyReport existing = dailyReportMapper.selectOne(
                new LambdaQueryWrapper<DailyReport>()
                        .eq(DailyReport::getUserId, userId)
                        .eq(DailyReport::getReportDate, reportDate));
        if (existing != null) {
            log.info("用户 {} 的 {} 日报已存在，跳过", userId, reportDate);
            return;
        }

        UploadedFile latestFile = uploadedFileMapper.selectOne(
                new LambdaQueryWrapper<UploadedFile>()
                        .eq(UploadedFile::getUserId, userId)
                        .orderByDesc(UploadedFile::getUploadedAt)
                        .last("LIMIT 1"));
        if (latestFile == null) {
            log.warn("用户 {} 无上传文件，跳过自动日报", userId);
            return;
        }

        String filePath = latestFile.getFilePath().replace('\\', '/');
        String dateStr = reportDate.toString();
        String responseBody = aiServiceClient.postJson(
                "/report/generate",
                new AiReportRequest(latestFile.getId(), filePath, dateStr, dateStr));

        JsonNode root = objectMapper.readTree(responseBody);
        String content = root.path("content").asText();

        DailyReport report = new DailyReport();
        report.setUserId(userId);
        report.setReportDate(reportDate);
        report.setContent(content);
        report.setCreatedAt(LocalDateTime.now());
        dailyReportMapper.insert(report);

        mailNotificationService.sendDailyReportNotice(userId, reportDate, content);
        log.info("用户 {} 自动日报已生成", userId);
    }
}
