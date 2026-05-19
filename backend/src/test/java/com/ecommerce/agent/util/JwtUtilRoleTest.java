package com.ecommerce.agent.util;

import com.ecommerce.agent.config.AppProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtUtilRoleTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("test-secret-key-for-jwt-unit-tests-32bytes!");
        props.getJwt().setExpirationDays(1);
        jwtUtil = new JwtUtil(props);
    }

    @Test
    void generateToken_includesRoleClaim() {
        String token = jwtUtil.generateToken(1L, "admin", "ADMIN");
        Claims claims = jwtUtil.parseToken(token);
        assertEquals("1", claims.getSubject());
        assertEquals("admin", claims.get("username", String.class));
        assertEquals("ADMIN", jwtUtil.getRole(token));
    }

    @Test
    void getRole_defaultsToUserWhenMissing() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("test-secret-key-for-jwt-unit-tests-32bytes!");
        JwtUtil legacy = new JwtUtil(props);
        String token = legacy.generateToken(2L, "user");
        assertEquals("USER", legacy.getRole(token));
    }
}
