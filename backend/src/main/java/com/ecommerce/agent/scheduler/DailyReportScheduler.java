package com.ecommerce.agent.scheduler;

import com.ecommerce.agent.service.DailyReportJobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class DailyReportScheduler {

    private final DailyReportJobService dailyReportJobService;

    @Scheduled(cron = "0 0 8 * * ?")
    public void generateMorningReports() {
        log.info("触发每日 8:00 自动日报任务");
        dailyReportJobService.generateDailyReportsForProUsers();
    }
}
