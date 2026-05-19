package com.ecommerce.agent.interceptor;

import com.ecommerce.agent.context.UserContext;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.user.UserStatus;
import com.ecommerce.agent.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            writeUnauthorized(response, "未登录或 Token 无效");
            return false;
        }

        String token = authHeader.substring(7);
        try {
            Long userId = jwtUtil.getUserId(token);
            User user = userMapper.selectById(userId);
            if (user == null) {
                writeUnauthorized(response, "用户不存在");
                return false;
            }
            if (UserStatus.DISABLED.equals(user.getStatus())) {
                writeUnauthorized(response, "账号已禁用");
                return false;
            }
            UserContext.setUserId(userId);
            UserContext.setRole(jwtUtil.getRole(token));
            return true;
        } catch (Exception e) {
            writeUnauthorized(response, "Token 已过期或无效");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        var body = new java.util.LinkedHashMap<String, Object>();
        body.put("code", 401);
        body.put("message", message);
        body.put("data", null);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
