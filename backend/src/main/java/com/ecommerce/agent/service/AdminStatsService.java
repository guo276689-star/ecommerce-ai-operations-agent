package com.ecommerce.agent.service;

import com.ecommerce.agent.plan.PlanType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> getOverview(String range) {
        int days = "30d".equalsIgnoreCase(range) ? 30 : 7;
        LocalDateTime since = LocalDate.now().minusDays(days - 1L).atStartOfDay();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalUsers", count("SELECT COUNT(*) FROM users"));
        m.put("newUsersToday", count("SELECT COUNT(*) FROM users WHERE created_at >= CURRENT_DATE"));
        m.put("activeUsers7d", count(
                "SELECT COUNT(DISTINCT user_id) FROM ai_usage_logs WHERE created_at >= ?",
                since));
        m.put("proUsers", count(
                "SELECT COUNT(*) FROM user_plan WHERE plan_type = ? AND (expire_at IS NULL OR expire_at > NOW())",
                PlanType.PRO.getCode()));
        m.put("totalUploads", count("SELECT COUNT(*) FROM uploaded_files"));
        m.put("totalAnalyses", count("SELECT COUNT(*) FROM ai_usage_logs"));
        m.put("paidOrdersToday", count(
                "SELECT COUNT(*) FROM payment_orders WHERE status = 'PAID' AND paid_at >= CURRENT_DATE"));
        m.put("revenueTodayFen", sum(
                "SELECT COALESCE(SUM(amount_fen),0) FROM payment_orders WHERE status = 'PAID' AND paid_at >= CURRENT_DATE"));
        m.put("revenueMonthFen", sum(
                "SELECT COALESCE(SUM(amount_fen),0) FROM payment_orders WHERE status = 'PAID' AND paid_at >= date_trunc('month', CURRENT_DATE)"));
        m.put("totalCreditsBalance", sum("SELECT COALESCE(SUM(balance),0) FROM user_wallet"));
        m.put("totalPromptTokens", sum("SELECT COALESCE(SUM(prompt_tokens),0) FROM ai_usage_logs"));
        m.put("totalCompletionTokens", sum("SELECT COALESCE(SUM(completion_tokens),0) FROM ai_usage_logs"));
        m.put("estimatedCostFen", sum("SELECT COALESCE(SUM(estimated_cost_fen),0) FROM ai_usage_logs"));
        m.put("rangeDays", days);
        return m;
    }

    public List<Map<String, Object>> getTrend(String metric, int days) {
        String sql = switch (metric != null ? metric : "registrations") {
            case "revenue" -> """
                    SELECT DATE(paid_at) AS d, COALESCE(SUM(amount_fen),0) AS v
                    FROM payment_orders WHERE status = 'PAID' AND paid_at >= ?
                    GROUP BY DATE(paid_at) ORDER BY d
                    """;
            case "tokens" -> """
                    SELECT DATE(created_at) AS d,
                           COALESCE(SUM(prompt_tokens + completion_tokens),0) AS v
                    FROM ai_usage_logs WHERE created_at >= ?
                    GROUP BY DATE(created_at) ORDER BY d
                    """;
            default -> """
                    SELECT DATE(created_at) AS d, COUNT(*) AS v
                    FROM users WHERE created_at >= ?
                    GROUP BY DATE(created_at) ORDER BY d
                    """;
        };
        LocalDateTime since = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        return jdbcTemplate.query(sql, (rs, i) -> {
            Map<String, Object> row = new HashMap<>();
            row.put("date", rs.getDate("d").toLocalDate().toString());
            row.put("value", rs.getLong("v"));
            return row;
        }, since);
    }

    public Map<String, Object> getUsageSummary(LocalDateTime from, LocalDateTime to) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("promptTokens", sumBetween(
                "SELECT COALESCE(SUM(prompt_tokens),0) FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?",
                from, to));
        m.put("completionTokens", sumBetween(
                "SELECT COALESCE(SUM(completion_tokens),0) FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?",
                from, to));
        m.put("estimatedCostFen", sumBetween(
                "SELECT COALESCE(SUM(estimated_cost_fen),0) FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?",
                from, to));
        m.put("creditsCharged", sumBetween(
                "SELECT COALESCE(SUM(credits_charged),0) FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?",
                from, to));
        m.put("callCount", sumBetween(
                "SELECT COUNT(*) FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?",
                from, to));
        m.put("byAction", jdbcTemplate.query("""
                SELECT action, COUNT(*) AS cnt,
                       COALESCE(SUM(prompt_tokens + completion_tokens),0) AS tokens
                FROM ai_usage_logs WHERE created_at >= ? AND created_at < ?
                GROUP BY action ORDER BY tokens DESC
                """, (rs, i) -> {
            Map<String, Object> row = new HashMap<>();
            row.put("action", rs.getString("action"));
            row.put("count", rs.getLong("cnt"));
            row.put("tokens", rs.getLong("tokens"));
            return row;
        }, from, to));
        return m;
    }

    public Map<String, Object> listUsageLogs(int page, int size, Long userId, String action) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            where.append(" AND user_id = ? ");
            args.add(userId);
        }
        if (action != null && !action.isBlank()) {
            where.append(" AND action = ? ");
            args.add(action);
        }
        long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ai_usage_logs" + where, Long.class, args.toArray());
        int offset = (page - 1) * size;
        String sql = """
                SELECT id, user_id, action, file_id, prompt_tokens, completion_tokens,
                       credits_charged, estimated_cost_fen, created_at
                FROM ai_usage_logs
                """ + where + " ORDER BY created_at DESC LIMIT ? OFFSET ?";
        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(size);
        queryArgs.add(offset);
        List<Map<String, Object>> records = jdbcTemplate.query(sql, (rs, i) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getLong("id"));
            row.put("userId", rs.getLong("user_id"));
            row.put("action", rs.getString("action"));
            row.put("fileId", rs.getObject("file_id"));
            row.put("promptTokens", rs.getInt("prompt_tokens"));
            row.put("completionTokens", rs.getInt("completion_tokens"));
            row.put("creditsCharged", rs.getInt("credits_charged"));
            row.put("estimatedCostFen", rs.getInt("estimated_cost_fen"));
            row.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime().toString());
            return row;
        }, queryArgs.toArray());
        Map<String, Object> out = new HashMap<>();
        out.put("total", total);
        out.put("records", records);
        return out;
    }

    private long count(String sql, Object... args) {
        Long v = jdbcTemplate.queryForObject(sql, Long.class, args);
        return v != null ? v : 0L;
    }

    private long sum(String sql, Object... args) {
        Long v = jdbcTemplate.queryForObject(sql, Long.class, args);
        return v != null ? v : 0L;
    }

    private long sumBetween(String sql, LocalDateTime from, LocalDateTime to) {
        Long v = jdbcTemplate.queryForObject(sql, Long.class, from, to);
        return v != null ? v : 0L;
    }
}
