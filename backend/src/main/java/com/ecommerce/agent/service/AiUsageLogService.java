package com.ecommerce.agent.service;

import com.ecommerce.agent.client.AiUsageHolder;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.credit.CreditChargeResult;
import com.ecommerce.agent.entity.AiUsageLog;
import com.ecommerce.agent.mapper.AiUsageLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AiUsageLogService {

    private final AiUsageLogMapper aiUsageLogMapper;

    public void log(Long userId, CreditAction action, CreditChargeResult charge,
                    Long fileId, AiUsageHolder.AiUsage usage) {
        AiUsageLog log = new AiUsageLog();
        log.setUserId(userId);
        log.setAction(action.name());
        log.setFileId(fileId);
        log.setCreditsCharged(charge != null ? charge.getCreditsCharged() : 0);
        if (usage != null && usage.hasData()) {
            log.setPromptTokens(usage.promptTokens());
            log.setCompletionTokens(usage.completionTokens());
        } else {
            log.setPromptTokens(0);
            log.setCompletionTokens(0);
        }
        log.setCreatedAt(LocalDateTime.now());
        aiUsageLogMapper.insert(log);
    }
}
