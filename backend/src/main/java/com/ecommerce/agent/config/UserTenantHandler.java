package com.ecommerce.agent.config;

import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.ecommerce.agent.context.UserContext;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;

import java.util.Set;

public class UserTenantHandler implements TenantLineHandler {

    private static final Set<String> TENANT_TABLES = Set.of(
            "uploaded_files", "reports", "daily_reports", "user_plan"
    );

    @Override
    public Expression getTenantId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return new LongValue(-1L);
        }
        return new LongValue(userId);
    }

    @Override
    public String getTenantIdColumn() {
        return "user_id";
    }

    @Override
    public boolean ignoreTable(String tableName) {
        if (tableName == null) {
            return true;
        }
        String normalized = tableName.toLowerCase().replace("\"", "");
        return !TENANT_TABLES.contains(normalized);
    }
}
