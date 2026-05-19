package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.plan.PlanType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final CreditService creditService;
    private final PlanService planService;
    private final BillingService billingService;
    private final AdminAuditService adminAuditService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public Map<String, Object> listUsers(int page, int size, String keyword, String plan, String status) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (u.username ILIKE ? OR u.email ILIKE ?) ");
            String pattern = "%" + keyword.trim() + "%";
            args.add(pattern);
            args.add(pattern);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND u.status = ? ");
            args.add(status);
        }
        if (PlanType.PRO.getCode().equalsIgnoreCase(plan)) {
            where.append("""
                     AND up.plan_type = 'pro'
                     AND (up.expire_at IS NULL OR up.expire_at > NOW())
                    """);
        } else if (PlanType.FREE.getCode().equalsIgnoreCase(plan)) {
            where.append("""
                     AND (
                       up.user_id IS NULL
                       OR up.plan_type <> 'pro'
                       OR (up.expire_at IS NOT NULL AND up.expire_at <= NOW())
                     )
                    """);
        }

        String fromClause = """
                FROM users u
                LEFT JOIN user_plan up ON up.user_id = u.id
                LEFT JOIN user_wallet w ON w.user_id = u.id
                """;
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT u.id) " + fromClause + where, Long.class, args.toArray());

        int offset = (page - 1) * size;
        String dataSql = """
                SELECT DISTINCT u.id, u.username, u.email, u.role, u.status, u.created_at, u.last_login_at,
                       up.plan_type, up.expire_at,
                       COALESCE(w.balance, 0) AS balance
                """ + fromClause + where + """
                 ORDER BY u.created_at DESC
                 LIMIT ? OFFSET ?
                """;
        List<Object> queryArgs = new ArrayList<>(args);
        queryArgs.add(size);
        queryArgs.add(offset);

        List<Map<String, Object>> records = jdbcTemplate.query(dataSql, (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getLong("id"));
            m.put("username", rs.getString("username"));
            m.put("email", maskEmail(rs.getString("email")));
            m.put("role", rs.getString("role"));
            m.put("status", rs.getString("status"));
            Timestamp created = rs.getTimestamp("created_at");
            Timestamp lastLogin = rs.getTimestamp("last_login_at");
            m.put("createdAt", created != null ? created.toLocalDateTime().toString() : null);
            m.put("lastLoginAt", lastLogin != null ? lastLogin.toLocalDateTime().toString() : null);
            String planType = rs.getString("plan_type");
            Timestamp expireAt = rs.getTimestamp("expire_at");
            boolean pro = "pro".equalsIgnoreCase(planType)
                    && (expireAt == null || expireAt.toLocalDateTime().isAfter(java.time.LocalDateTime.now()));
            m.put("planType", pro ? PlanType.PRO.getCode() : PlanType.FREE.getCode());
            m.put("balance", rs.getInt("balance"));
            return m;
        }, queryArgs.toArray());

        Map<String, Object> out = new HashMap<>();
        out.put("total", total != null ? total : 0L);
        out.put("records", records);
        return out;
    }

    public Map<String, Object> getUserDetail(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("email", user.getEmail());
        m.put("role", user.getRole());
        m.put("status", user.getStatus());
        m.put("createdAt", user.getCreatedAt());
        m.put("lastLoginAt", user.getLastLoginAt());
        m.put("plan", planService.getPlanInfo(userId));
        m.put("wallet", billingService.getWallet(userId));
        return m;
    }

    @Transactional
    public void updateStatus(Long userId, String status) {
        User user = requireUser(userId);
        user.setStatus(status);
        userMapper.updateById(user);
        adminAuditService.log("USER_STATUS", "USER", String.valueOf(userId), Map.of("status", status));
    }

    @Transactional
    public int adjustCredits(Long userId, int delta, String remark) {
        requireUser(userId);
        int balance = creditService.adjustCredits(userId, delta, remark);
        adminAuditService.log("CREDIT_ADJUST", "USER", String.valueOf(userId),
                Map.of("delta", delta, "remark", remark));
        return balance;
    }

    @Transactional
    public void grantPro(Long userId, int days, Integer giftCredits) {
        requireUser(userId);
        planService.activatePro(userId, days, 3, "admin-grant");
        if (giftCredits != null && giftCredits > 0) {
            creditService.addCredits(userId, giftCredits, CreditService.BIZ_GIFT,
                    "admin-grant", "管理员开通 Pro 赠送");
        }
        adminAuditService.log("PRO_GRANT", "USER", String.valueOf(userId),
                Map.of("days", days, "giftCredits", giftCredits));
    }

    @Transactional
    public void resetPassword(Long userId, String newPassword) {
        User user = requireUser(userId);
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
        adminAuditService.log("USER_RESET_PASSWORD", "USER", String.valueOf(userId), null);
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
