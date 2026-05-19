package com.ecommerce.agent.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.AdminAuditLog;
import com.ecommerce.agent.mapper.AdminAuditLogMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminAuditService {

    private final AdminAuditLogMapper adminAuditLogMapper;
    private final ObjectMapper objectMapper;

    public void log(String action, String targetType, String targetId, Object detail) {
        AdminAuditLog row = new AdminAuditLog();
        row.setAdminId(UserContext.getUserId());
        row.setAction(action);
        row.setTargetType(targetType);
        row.setTargetId(targetId);
        row.setDetailJson(toJson(detail));
        row.setIp(resolveClientIp());
        row.setCreatedAt(LocalDateTime.now());
        adminAuditLogMapper.insert(row);
    }

    public Map<String, Object> list(int page, int size) {
        Page<AdminAuditLog> result = adminAuditLogMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<AdminAuditLog>().orderByDesc(AdminAuditLog::getCreatedAt));
        Map<String, Object> out = new HashMap<>();
        out.put("total", result.getTotal());
        out.put("records", result.getRecords().stream().map(this::toMap).collect(Collectors.toList()));
        return out;
    }

    private Map<String, Object> toMap(AdminAuditLog log) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", log.getId());
        m.put("adminId", log.getAdminId());
        m.put("action", log.getAction());
        m.put("targetType", log.getTargetType());
        m.put("targetId", log.getTargetId());
        m.put("detailJson", log.getDetailJson());
        m.put("ip", log.getIp());
        m.put("createdAt", log.getCreatedAt() != null ? log.getCreatedAt().toString() : null);
        return m;
    }

    private String toJson(Object detail) {
        if (detail == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException e) {
            return String.valueOf(detail);
        }
    }

    private String resolveClientIp() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
