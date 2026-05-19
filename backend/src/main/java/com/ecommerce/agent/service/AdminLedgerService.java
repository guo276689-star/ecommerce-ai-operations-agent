package com.ecommerce.agent.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminLedgerService {

    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> search(int page, int size, Long userId, String bizType,
                                      String from, String to, String keyword) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            where.append(" AND cl.user_id = ? ");
            args.add(userId);
        }
        if (bizType != null && !bizType.isBlank()) {
            where.append(" AND cl.biz_type = ? ");
            args.add(bizType);
        }
        if (from != null && !from.isBlank()) {
            where.append(" AND cl.created_at >= ? ");
            args.add(LocalDate.parse(from).atStartOfDay());
        }
        if (to != null && !to.isBlank()) {
            where.append(" AND cl.created_at < ? ");
            args.add(LocalDate.parse(to).plusDays(1).atStartOfDay());
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (cl.remark ILIKE ? OR cl.biz_id ILIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            args.add(pattern);
            args.add(pattern);
        }

        String countSql = "SELECT COUNT(*) FROM credit_ledger cl " + where;
        Long total = jdbcTemplate.queryForObject(countSql, Long.class, args.toArray());

        int offset = (page - 1) * size;
        String dataSql = """
                SELECT cl.id, cl.user_id, u.username, cl.delta, cl.balance_after, cl.biz_type,
                       cl.biz_id, cl.remark, cl.created_at
                FROM credit_ledger cl
                LEFT JOIN users u ON u.id = cl.user_id
                """ + where + " ORDER BY cl.created_at DESC LIMIT ? OFFSET ?";
        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(size);
        queryArgs.add(offset);

        List<Map<String, Object>> records = jdbcTemplate.query(dataSql, (rs, i) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getLong("id"));
            row.put("userId", rs.getLong("user_id"));
            row.put("username", rs.getString("username"));
            row.put("delta", rs.getInt("delta"));
            row.put("balanceAfter", rs.getInt("balance_after"));
            row.put("bizType", rs.getString("biz_type"));
            row.put("bizId", rs.getString("biz_id"));
            row.put("remark", rs.getString("remark"));
            var ts = rs.getTimestamp("created_at");
            row.put("createdAt", ts != null ? ts.toLocalDateTime().toString() : null);
            return row;
        }, queryArgs.toArray());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total != null ? total : 0L);
        out.put("records", records);
        return out;
    }
}
