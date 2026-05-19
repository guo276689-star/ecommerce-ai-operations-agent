package com.ecommerce.agent.service;

import com.ecommerce.agent.client.AiServiceClient;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.credit.CreditCheck;
import com.ecommerce.agent.credit.CreditAction;
import com.ecommerce.agent.dto.AiCompareInsightRequest;
import com.ecommerce.agent.dto.AiCompareReportRequest;
import com.ecommerce.agent.dto.compare.CompareAgentQueryRequest;
import com.ecommerce.agent.dto.compare.CompareRunRequest;
import com.ecommerce.agent.entity.ShopProfile;
import com.ecommerce.agent.shop.DataKind;
import com.ecommerce.agent.shop.ShopProfileType;
import com.ecommerce.agent.util.CompareInsightValidator;
import com.ecommerce.agent.util.CompareMatchUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompareService {

    private final ShopProfileService shopProfileService;
    private final JdbcTemplate jdbcTemplate;
    private final AiServiceClient aiServiceClient;
    private final ObjectMapper objectMapper;
    private final WorkbenchNotificationService workbenchNotificationService;

    public Map<String, Object> compareReadiness(Long ownShopId) {
        Long userId = UserContext.getUserId();
        ShopProfile own = shopProfileService.requireOwned(ownShopId);
        if (!ShopProfileType.OWN.equals(own.getProfileType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ownShopId 须为自营店铺");
        }
        List<Map<String, Object>> analyzed = jdbcTemplate.queryForList(
                """
                SELECT f.id AS fileId, f.original_name AS fileName
                FROM uploaded_files f
                INNER JOIN analysis_results ar ON ar.file_id = f.id
                WHERE f.user_id = ? AND f.shop_id = ? AND f.data_kind = ?
                ORDER BY ar.created_at DESC
                LIMIT 1
                """,
                userId, ownShopId, DataKind.OWN_ORDERS);

        Map<String, Object> out = new LinkedHashMap<>();
        if (!analyzed.isEmpty()) {
            out.put("ready", true);
            out.put("analyzedFileId", analyzed.get(0).get("fileId"));
            out.put("fileName", analyzed.get(0).get("fileName"));
            out.put("message", "已完成自营数据分析，可进行竞品对比");
            return out;
        }

        List<Map<String, Object>> pending = jdbcTemplate.queryForList(
                """
                SELECT f.id AS fileId, f.original_name AS fileName
                FROM uploaded_files f
                WHERE f.user_id = ? AND f.shop_id = ? AND f.data_kind = ?
                  AND NOT EXISTS (SELECT 1 FROM analysis_results ar WHERE ar.file_id = f.id)
                ORDER BY f.uploaded_at DESC
                LIMIT 1
                """,
                userId, ownShopId, DataKind.OWN_ORDERS);

        out.put("ready", false);
        out.put("analyzedFileId", null);
        if (!pending.isEmpty()) {
            out.put("pendingFileId", pending.get(0).get("fileId"));
            out.put("pendingFileName", pending.get(0).get("fileName"));
            out.put("message", "已上传经营订单但尚未完成 AI 分析，请打开分析页完成分析");
        } else {
            out.put("pendingFileId", null);
            out.put("message", "请先在「数据分析」上传该自营店铺的经营订单并完成 AI 分析");
        }
        return out;
    }

    @CreditCheck(action = CreditAction.COMPARE_INSIGHT)
    public Map<String, Object> runCompare(CompareRunRequest request) {
        return executeCompare(request);
    }

    @CreditCheck(action = CreditAction.COMPARE_INSIGHT)
    public Map<String, Object> runFullReport(CompareRunRequest request) {
        Map<String, Object> base = executeCompare(request);
        Long userId = UserContext.getUserId();
        base.put("dualTrends", buildDualTrends(userId, request.getOwnShopId(), request.getCompetitorShopId()));
        Map<String, Object> retrieval = buildRetrieval(userId, request.getOwnShopId(), request.getCompetitorShopId());
        try {
            String body = aiServiceClient.postJson("/compare/report", new AiCompareReportRequest(retrieval));
            JsonNode root = objectMapper.readTree(body);
            base.put("reportMarkdown", root.path("reportMarkdown").asText(""));
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "对比报告生成失败: " + e.getMessage());
        }
        return base;
    }

    private Map<String, Object> executeCompare(CompareRunRequest request) {
        Long userId = UserContext.getUserId();
        shopProfileService.validateComparePair(request.getOwnShopId(), request.getCompetitorShopId());
        ensureOwnShopAnalyzed(userId, request.getOwnShopId());

        Map<String, Object> retrieval = buildRetrieval(userId, request.getOwnShopId(), request.getCompetitorShopId());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> matchedPairs = (List<Map<String, Object>>) retrieval.get("matchedPairs");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> ruleAlerts = (List<Map<String, Object>>) retrieval.get("ruleAlerts");

        ShopProfile compShop = shopProfileService.requireOwned(request.getCompetitorShopId());
        for (Map<String, Object> alert : ruleAlerts) {
            workbenchNotificationService.addSignal(
                    userId,
                    request.getCompetitorShopId(),
                    "COMPARE_PRICE",
                    String.valueOf(alert.getOrDefault("level", "warning")),
                    String.valueOf(alert.get("title")),
                    String.valueOf(alert.get("content")),
                    "compare",
                    request.getOwnShopId() + ":" + request.getCompetitorShopId());
        }

        Map<String, Object> aiResult;
        try {
            String body = aiServiceClient.postJson("/compare/insight", new AiCompareInsightRequest(retrieval));
            JsonNode root = objectMapper.readTree(body);
            Map<String, Object> parsed = objectMapper.convertValue(root, Map.class);
            Set<String> allowed = collectAllowedNames(retrieval);
            aiResult = CompareInsightValidator.filter(parsed, allowed);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI 对比解读失败: " + e.getMessage());
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> insights = (List<Map<String, Object>>) aiResult.getOrDefault("insights", List.of());
        for (Map<String, Object> ins : insights) {
            workbenchNotificationService.addSignal(
                    userId,
                    request.getCompetitorShopId(),
                    "COMPARE_AI",
                    "info",
                    "AI：" + ins.get("productName"),
                    String.valueOf(ins.get("summary")),
                    "compare_ai",
                    String.valueOf(ins.get("productName")));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("matchedCount", matchedPairs.size());
        result.put("matchedPairs", matchedPairs);
        result.put("ruleAlerts", ruleAlerts);
        result.put("insights", insights);
        result.put("disclaimer", aiResult.get("disclaimer"));
        result.put("ownShopId", request.getOwnShopId());
        result.put("competitorShopId", request.getCompetitorShopId());
        result.put("competitorShopName", compShop.getName());
        return result;
    }

    @CreditCheck(action = CreditAction.AGENT_QUERY)
    public Map<String, Object> agentQuery(CompareAgentQueryRequest request) {
        Long userId = UserContext.getUserId();
        shopProfileService.validateComparePair(request.getOwnShopId(), request.getCompetitorShopId());
        ensureOwnShopAnalyzed(userId, request.getOwnShopId());
        Map<String, Object> retrieval = buildRetrieval(userId, request.getOwnShopId(), request.getCompetitorShopId());
        try {
            var payload = new LinkedHashMap<String, Object>();
            payload.put("retrieval", retrieval);
            payload.put("question", request.getQuestion());
            String body = aiServiceClient.postJson("/compare/agent-query", payload);
            return objectMapper.readValue(body, Map.class);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "竞品 Agent 问答失败: " + e.getMessage());
        }
    }

    public Map<String, Object> buildDualTrends(Long userId, Long ownShopId, Long competitorShopId) {
        LocalDate since = LocalDate.now().minusDays(6);
        List<Map<String, Object>> ownRows = jdbcTemplate.queryForList(
                """
                SELECT date_trunc('day', o.created_at)::date AS d,
                       ROUND(COALESCE(SUM(o.amount),0)::numeric, 2) AS v
                FROM orders o
                JOIN uploaded_files f ON f.id = o.file_id
                WHERE o.owner_user_id = ? AND f.shop_id = ? AND o.created_at >= ?
                GROUP BY 1 ORDER BY 1
                """,
                userId, ownShopId, since.atStartOfDay());
        if (ownRows.isEmpty()) {
            ownRows = jdbcTemplate.queryForList(
                    """
                    SELECT date_trunc('day', o.created_at)::date AS d,
                           ROUND(COALESCE(SUM(o.amount),0)::numeric, 2) AS v
                    FROM orders o
                    JOIN uploaded_files f ON f.id = o.file_id
                    WHERE o.owner_user_id = ? AND f.shop_id = ?
                    GROUP BY 1 ORDER BY 1 DESC
                    LIMIT 7
                    """,
                    userId, ownShopId);
            java.util.Collections.reverse(ownRows);
        }

        List<Map<String, Object>> compRows = jdbcTemplate.queryForList(
                """
                SELECT ci.snapshot_date AS d,
                       ROUND(COALESCE(SUM(ci.price * COALESCE(ci.sales_est, 1)),0)::numeric, 2) AS v
                FROM competitor_items ci
                JOIN uploaded_files f ON f.id = ci.file_id
                WHERE ci.user_id = ? AND ci.shop_id = ?
                  AND f.data_kind = 'COMPETITOR_SNAPSHOT'
                  AND ci.snapshot_date >= ?
                GROUP BY ci.snapshot_date ORDER BY ci.snapshot_date
                """,
                userId, competitorShopId, since);
        if (compRows.isEmpty()) {
            compRows = jdbcTemplate.queryForList(
                    """
                    SELECT ci.snapshot_date AS d,
                           ROUND(COALESCE(SUM(ci.price * COALESCE(ci.sales_est, 1)),0)::numeric, 2) AS v
                    FROM competitor_items ci
                    JOIN uploaded_files f ON f.id = ci.file_id
                    WHERE ci.user_id = ? AND ci.shop_id = ?
                      AND f.data_kind = 'COMPETITOR_SNAPSHOT'
                    GROUP BY ci.snapshot_date ORDER BY ci.snapshot_date DESC
                    LIMIT 7
                    """,
                    userId, competitorShopId);
            java.util.Collections.reverse(compRows);
        }

        Set<String> dates = new LinkedHashSet<>();
        for (Map<String, Object> r : ownRows) {
            if (r.get("d") != null) {
                dates.add(r.get("d").toString());
            }
        }
        for (Map<String, Object> r : compRows) {
            if (r.get("d") != null) {
                dates.add(r.get("d").toString());
            }
        }
        List<String> sortedDates = new ArrayList<>(dates);
        sortedDates.sort(String::compareTo);

        Map<String, Double> ownMap = new LinkedHashMap<>();
        for (Map<String, Object> r : ownRows) {
            ownMap.put(r.get("d").toString(), toDouble(r.get("v")));
        }
        Map<String, Double> compMap = new LinkedHashMap<>();
        for (Map<String, Object> r : compRows) {
            compMap.put(r.get("d").toString(), toDouble(r.get("v")));
        }

        List<Double> ownGmv = new ArrayList<>();
        List<Double> competitorGmv = new ArrayList<>();
        for (String d : sortedDates) {
            ownGmv.add(ownMap.getOrDefault(d, 0.0));
            competitorGmv.add(compMap.getOrDefault(d, 0.0));
        }

        Map<String, Object> trends = new LinkedHashMap<>();
        trends.put("dates", sortedDates);
        trends.put("ownGmv", ownGmv);
        trends.put("competitorGmv", competitorGmv);
        trends.put("ownLabel", "自营 GMV");
        trends.put("competitorLabel", "竞品估算 GMV（价×量）");
        return trends;
    }

    private void ensureOwnShopAnalyzed(Long userId, Long ownShopId) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM analysis_results ar
                INNER JOIN uploaded_files f ON f.id = ar.file_id
                WHERE f.user_id = ? AND f.shop_id = ? AND f.data_kind = ?
                """,
                Long.class,
                userId, ownShopId, DataKind.OWN_ORDERS);
        if (count == null || count == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "请先在「数据分析」为该自营店铺上传经营订单并完成 AI 分析，再开展竞品对比");
        }
    }

    private Map<String, Object> buildRetrieval(Long userId, Long ownShopId, Long competitorShopId) {
        LocalDate since = LocalDate.now().minusDays(6);
        List<Map<String, Object>> ownProducts = jdbcTemplate.queryForList(
                """
                SELECT o.product_name AS productName,
                       ROUND(COALESCE(SUM(o.amount),0)::numeric, 2) AS gmv7d,
                       COALESCE(SUM(o.quantity),0) AS sales7d
                FROM orders o
                JOIN uploaded_files f ON f.id = o.file_id
                WHERE o.owner_user_id = ? AND f.shop_id = ?
                  AND o.created_at >= ?
                GROUP BY o.product_name
                ORDER BY gmv7d DESC
                LIMIT 50
                """,
                userId, ownShopId, since.atStartOfDay());

        List<Map<String, Object>> competitorProducts = loadLatestCompetitorItems(userId, competitorShopId);
        List<Map<String, Object>> matchedPairs = CompareMatchUtil.matchProducts(ownProducts, competitorProducts);

        Set<String> matchedOwn = matchedPairs.stream()
                .map(m -> String.valueOf(m.get("ownProductName")))
                .collect(Collectors.toSet());
        Set<String> matchedComp = matchedPairs.stream()
                .map(m -> String.valueOf(m.get("competitorProductName")))
                .collect(Collectors.toSet());

        List<Map<String, Object>> ownOnly = ownProducts.stream()
                .filter(p -> !matchedOwn.contains(String.valueOf(p.get("productName"))))
                .limit(10)
                .toList();
        List<Map<String, Object>> competitorOnly = competitorProducts.stream()
                .filter(p -> !matchedComp.contains(String.valueOf(p.get("productName"))))
                .limit(10)
                .toList();

        List<Map<String, Object>> ruleAlerts = buildRuleAlerts(matchedPairs);

        Map<String, Object> retrieval = new LinkedHashMap<>();
        retrieval.put("ownShopId", ownShopId);
        retrieval.put("competitorShopId", competitorShopId);
        retrieval.put("matchedPairs", matchedPairs);
        retrieval.put("ownOnlyProducts", ownOnly);
        retrieval.put("competitorOnlyProducts", competitorOnly);
        retrieval.put("ruleAlerts", ruleAlerts);
        retrieval.put("allowedProductNames", new ArrayList<>(collectAllowedNames(retrieval)));
        return retrieval;
    }

    private List<Map<String, Object>> loadLatestCompetitorItems(Long userId, Long competitorShopId) {
        List<Map<String, Object>> files = jdbcTemplate.queryForList(
                """
                SELECT id FROM uploaded_files
                WHERE user_id = ? AND shop_id = ? AND data_kind = 'COMPETITOR_SNAPSHOT'
                ORDER BY uploaded_at DESC LIMIT 1
                """,
                userId, competitorShopId);
        if (files.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "竞品档案尚无快照，请先上传竞品 CSV");
        }
        Long fileId = ((Number) files.get(0).get("id")).longValue();
        return jdbcTemplate.queryForList(
                """
                SELECT product_name AS productName, price, sales_est AS salesEst, snapshot_date AS snapshotDate
                FROM competitor_items
                WHERE file_id = ? AND user_id = ?
                ORDER BY product_name
                """,
                fileId, userId);
    }

    private List<Map<String, Object>> buildRuleAlerts(List<Map<String, Object>> matchedPairs) {
        List<Map<String, Object>> alerts = new ArrayList<>();
        for (Map<String, Object> pair : matchedPairs) {
            double ownGmv = toDouble(pair.get("ownGmv7d"));
            double compPrice = toDouble(pair.get("competitorPrice"));
            if (compPrice <= 0 || ownGmv <= 0) {
                continue;
            }
            double ownUnit = ownGmv / Math.max(toDouble(pair.get("ownSales7d")), 1);
            if (compPrice < ownUnit * 0.9) {
                Map<String, Object> alert = new LinkedHashMap<>();
                alert.put("level", "warning");
                alert.put("title", "价格预警：" + pair.get("ownProductName"));
                alert.put("content", String.format(
                        "竞品价约 %.2f，自营近7天折算单价约 %.2f（仅基于上传表格）",
                        compPrice, ownUnit));
                alert.put("matchId", pair.get("matchId"));
                alerts.add(alert);
            }
        }
        return alerts;
    }

    private static double toDouble(Object o) {
        if (o == null) {
            return 0;
        }
        return ((Number) o).doubleValue();
    }

    private static Set<String> collectAllowedNames(Map<String, Object> retrieval) {
        Set<String> names = new HashSet<>();
        addNames(names, retrieval.get("matchedPairs"), "ownProductName", "competitorProductName");
        addNames(names, retrieval.get("ownOnlyProducts"), "productName");
        addNames(names, retrieval.get("competitorOnlyProducts"), "productName");
        return names;
    }

    @SuppressWarnings("unchecked")
    private static void addNames(Set<String> names, Object list, String... keys) {
        if (!(list instanceof List<?> l)) {
            return;
        }
        for (Object item : l) {
            if (item instanceof Map<?, ?> m) {
                for (String k : keys) {
                    Object v = m.get(k);
                    if (v != null && !String.valueOf(v).isBlank()) {
                        names.add(String.valueOf(v).trim());
                    }
                }
            }
        }
    }
}
