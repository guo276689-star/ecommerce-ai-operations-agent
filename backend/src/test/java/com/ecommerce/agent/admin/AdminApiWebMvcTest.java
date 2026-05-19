package com.ecommerce.agent.admin;

import com.ecommerce.agent.config.AppProperties;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.interceptor.AdminInterceptor;
import com.ecommerce.agent.interceptor.JwtInterceptor;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.service.AdminStatsService;
import com.ecommerce.agent.user.UserStatus;
import com.ecommerce.agent.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminApiWebMvcTest {

    @Mock
    private AdminStatsService adminStatsService;
    @Mock
    private UserMapper userMapper;

    private MockMvc mockMvc;
    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("test-secret-key-for-jwt-unit-tests-32bytes!");
        props.getJwt().setExpirationDays(1);
        jwtUtil = new JwtUtil(props);
        ObjectMapper objectMapper = new ObjectMapper();
        JwtInterceptor jwtInterceptor = new JwtInterceptor(jwtUtil, userMapper, objectMapper);
        AdminInterceptor adminInterceptor = new AdminInterceptor(objectMapper);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AdminDashboardController(adminStatsService))
                .addInterceptors(jwtInterceptor, adminInterceptor)
                .build();
    }

    @Test
    void overview_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void overview_withUserToken_returns403() throws Exception {
        mockActiveUser(2L);
        String token = jwtUtil.generateToken(2L, "normal", "USER");
        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void overview_withAdminToken_returns200() throws Exception {
        mockActiveUser(1L);
        when(adminStatsService.getOverview(eq("7d"))).thenReturn(Map.of("totalUsers", 10));
        String token = jwtUtil.generateToken(1L, "admin", "ADMIN");
        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalUsers").value(10));
    }

    private void mockActiveUser(long id) {
        User user = new User();
        user.setId(id);
        user.setStatus(UserStatus.ACTIVE);
        when(userMapper.selectById(id)).thenReturn(user);
    }
}
