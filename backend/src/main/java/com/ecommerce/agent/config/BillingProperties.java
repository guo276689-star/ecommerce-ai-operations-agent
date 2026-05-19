package com.ecommerce.agent.config;

import com.ecommerce.agent.credit.CreditAction;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "app.billing")
public class BillingProperties {

    private int registerGiftCredits = 20;
    private boolean mockPayEnabled = true;
    private Map<String, Integer> creditCosts = new HashMap<>();

    public int costFor(CreditAction action) {
        String key = switch (action) {
            case ANALYZE -> "analyze";
            case REPORT -> "report";
            case AGENT_QUERY -> "agent_query";
            case AGENT_SQL -> "agent_sql";
            case PDF_EXPORT -> "pdf_export";
            case COMPARE_INSIGHT -> "compare_insight";
        };
        return creditCosts.getOrDefault(key, defaultCost(action));
    }

    private static int defaultCost(CreditAction action) {
        return switch (action) {
            case ANALYZE -> 10;
            case REPORT -> 15;
            case AGENT_QUERY -> 25;
            case AGENT_SQL -> 20;
            case PDF_EXPORT -> 5;
            case COMPARE_INSIGHT -> 12;
        };
    }
}
