package com.ecommerce.agent.controller;

import com.ecommerce.agent.config.AppProperties;
import com.ecommerce.agent.dto.compare.CompareRunRequest;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.interceptor.JwtInterceptor;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.service.CompareService;
import com.ecommerce.agent.user.UserStatus;
import com.ecommerce.agent.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CompareApiWebMvcTest {

    @Mock
    private CompareService compareService;
    @Mock
    private com.ecommerce.agent.service.FileService fileService;
    @Mock
    private UserMapper userMapper;

    private MockMvc mockMvc;
    private JwtUtil jwtUtil;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("test-secret-key-for-jwt-unit-tests-32bytes!");
        props.getJwt().setExpirationDays(1);
        jwtUtil = new JwtUtil(props);
        JwtInterceptor jwtInterceptor = new JwtInterceptor(jwtUtil, userMapper, objectMapper);
        mockMvc = MockMvcBuilders.standaloneSetup(new CompareController(compareService, fileService))
                .addInterceptors(jwtInterceptor)
                .build();
    }

    @Test
    void runCompare_withoutToken_returns401() throws Exception {
        CompareRunRequest req = new CompareRunRequest();
        req.setOwnShopId(1L);
        req.setCompetitorShopId(2L);
        mockMvc.perform(post("/api/compare/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void runCompare_withToken_returns200() throws Exception {
        mockActiveUser(1L);
        when(compareService.runCompare(any())).thenReturn(Map.of("matchedCount", 2, "insights", Map.of()));

        CompareRunRequest req = new CompareRunRequest();
        req.setOwnShopId(1L);
        req.setCompetitorShopId(2L);
        String token = jwtUtil.generateToken(1L, "u1", "USER");

        mockMvc.perform(post("/api/compare/run")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(2));
    }

    private void mockActiveUser(long id) {
        User user = new User();
        user.setId(id);
        user.setStatus(UserStatus.ACTIVE);
        when(userMapper.selectById(id)).thenReturn(user);
    }
}
