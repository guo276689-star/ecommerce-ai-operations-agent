package com.ecommerce.agent.client;

/**
 * ThreadLocal holder for AI response token usage, consumed by CreditAspect.
 */
public class AiUsageHolder {

    private static final ThreadLocal<AiUsage> HOLDER = new ThreadLocal<>();

    private AiUsageHolder() {}

    public static void set(AiUsage usage) {
        HOLDER.set(usage);
    }

    public static AiUsage getAndClear() {
        AiUsage usage = HOLDER.get();
        if (usage != null) {
            HOLDER.remove();
        }
        return usage;
    }

    public static void clear() {
        HOLDER.remove();
    }

    public record AiUsage(int promptTokens, int completionTokens) {
        public boolean hasData() {
            return promptTokens > 0 || completionTokens > 0;
        }
    }
}
