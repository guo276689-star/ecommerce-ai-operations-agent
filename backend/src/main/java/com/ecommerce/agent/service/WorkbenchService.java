package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.UserNotification;
import com.ecommerce.agent.entity.WorkbenchSignal;
import com.ecommerce.agent.mapper.UserNotificationMapper;
import com.ecommerce.agent.mapper.WorkbenchSignalMapper;
import com.ecommerce.agent.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkbenchService {

    private final JdbcTemplate jdbcTemplate;
    private final DashboardService dashboardService;
    private final CreditService creditService;
    private final WorkbenchSignalMapper workbenchSignalMapper;
    private final UserNotificationMapper userNotificationMapper;
    private final ShopProfileService shopProfileService;

    public Map<String, Object> overview(int days, Long shopId) {
        Long userId = UserContext.getUserId();
        shopProfileService.ensureDefaultOwnShop(userId);
        Map<String, Object> out = new LinkedHashMap<>(dashboardService.getOverview(userId));
        LocalDate since = LocalDate.now().minusDays(Math.max(days, 1) - 1L);
        String shopFilter = shopId != null ? " AND f.shop_id = " + shopId : "";

        Map<String, Object> week = queryWeekStats(userId, since, shopFilter);
        if (toDouble(week.get("gmv7d")) <= 0 && toDouble(week.get("sales7d")) <= 0) {
            week = queryWeekStats(userId, null, shopFilter);
            out.put("statsScope", "all_uploaded_orders");
        } else {
            out.put("statsScope", "last_" + days + "_days");
        }
        out.put("gmv7d", week.get("gmv7d"));
        out.put("sales7d", week.get("sales7d"));
        out.put("uploadFiles7d", week.get("uploadFiles7d"));
        out.put("creditBalance", creditService.getBalance(userId));
        out.put("unreadSignals", countUnreadSignals(userId));
        out.put("days", days);
        out.put("shopId", shopId);
        return out;
    }

    public List<Map<String, Object>> trends(int days, String metric, Long shopId) {
        Long userId = UserContext.getUserId();
        LocalDate since = LocalDate.now().minusDays(Math.max(days, 1) - 1L);
        String shopFilter = shopId != null ? " AND f.shop_id = " + shopId : "";
        boolean sales = "sales".equalsIgnoreCase(metric);
        String valueExpr = sales ? "COALESCE(SUM(o.quantity),0)" : "COALESCE(SUM(o.amount),0)";

        List<Map<String, Object>> rows = queryDailyTrend(userId, since, shopFilter, valueExpr);
        if (rows.isEmpty()) {
            rows = queryDailyTrend(userId, null, shopFilter, valueExpr);
            return trimLastDays(rows, days);
        }
        return padCalendarDays(rows, since, LocalDate.now());
    }

    private Map<String, Object> queryWeekStats(Long userId, LocalDate since, String shopFilter) {
        String dateClause = since != null ? " AND o.created_at >= ?" : "";
        Object[] args = since != null
                ? new Object[] {userId, since.atStartOfDay()}
                : new Object[] {userId};
        return jdbcTemplate.queryForMap(
                """
                SELECT COALESCE(SUM(o.amount), 0) AS gmv7d,
                       COALESCE(SUM(o.quantity), 0) AS sales7d,
                       COUNT(DISTINCT o.file_id) AS uploadFiles7d
                FROM orders o
                JOIN uploaded_files f ON f.id = o.file_id
                WHERE o.owner_user_id = ?
                """ + dateClause + shopFilter,
                args);
    }

    private List<Map<String, Object>> queryDailyTrend(
            Long userId, LocalDate since, String shopFilter, String valueExpr) {
        String dateClause = since != null ? " AND o.created_at >= ?" : "";
        Object[] args = since != null
                ? new Object[] {userId, since.atStartOfDay()}
                : new Object[] {userId};
        return jdbcTemplate.queryForList(
                """
                SELECT date_trunc('day', o.created_at)::date AS d,
                """ + valueExpr + """
                 AS v
                FROM orders o
                JOIN uploaded_files f ON f.id = o.file_id
                WHERE o.owner_user_id = ?
                """ + dateClause + shopFilter + """
                 GROUP BY 1 ORDER BY 1
                """,
                args);
    }

    private static List<Map<String, Object>> padCalendarDays(
            List<Map<String, Object>> rows, LocalDate start, LocalDate end) {
        Map<String, Double> byDate = rows.stream()
                .filter(r -> r.get("d") != null)
                .collect(Collectors.toMap(
                        r -> r.get("d").toString(),
                        r -> toDouble(r.get("v")),
                        (a, b) -> a,
                        LinkedHashMap::new));
        List<Map<String, Object>> trend = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            Map<String, Object> point = new LinkedHashMap<>();
            String key = d.toString();
            point.put("date", key);
            point.put("value", byDate.getOrDefault(key, 0.0));
            trend.add(point);
        }
        return trend;
    }

    private static List<Map<String, Object>> trimLastDays(List<Map<String, Object>> rows, int days) {
        List<Map<String, Object>> trend = new ArrayList<>();
        int from = Math.max(0, rows.size() - days);
        for (int i = from; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            Map<String, Object> point = new LinkedHashMap<>();
            Object d = row.get("d");
            point.put("date", d != null ? d.toString() : null);
            point.put("value", row.get("v"));
            trend.add(point);
        }
        return trend;
    }

    private static double toDouble(Object o) {
        if (o == null) {
            return 0;
        }
        return ((Number) o).doubleValue();
    }

    public Map<String, Object> listSignals(int page, int size) {
        Long userId = UserContext.getUserId();
        Page<WorkbenchSignal> p = workbenchSignalMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<WorkbenchSignal>()
                        .eq(WorkbenchSignal::getUserId, userId)
                        .orderByDesc(WorkbenchSignal::getCreatedAt));
        return pageResult(p);
    }

    public Map<String, Object> listNotifications(int page, int size) {
        Long userId = UserContext.getUserId();
        Page<UserNotification> p = userNotificationMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<UserNotification>()
                        .eq(UserNotification::getUserId, userId)
                        .orderByDesc(UserNotification::getCreatedAt));
        return pageResult(p);
    }

    public void markSignalRead(Long signalId) {
        WorkbenchSignal s = workbenchSignalMapper.selectById(signalId);
        if (s == null || !UserContext.getUserId().equals(s.getUserId())) {
            return;
        }
        s.setReadAt(LocalDateTime.now());
        workbenchSignalMapper.updateById(s);
    }

    private long countUnreadSignals(Long userId) {
        Long c = workbenchSignalMapper.selectCount(
                new LambdaQueryWrapper<WorkbenchSignal>()
                        .eq(WorkbenchSignal::getUserId, userId)
                        .isNull(WorkbenchSignal::getReadAt));
        return c != null ? c : 0;
    }

    private static Map<String, Object> pageResult(Page<?> p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total", p.getTotal());
        m.put("records", p.getRecords());
        return m;
    }
}
