package com.ecommerce.agent.controller;

import com.ecommerce.agent.config.AppProperties;
import com.ecommerce.agent.dto.FileUploadResponse;
import com.ecommerce.agent.entity.User;
import com.ecommerce.agent.interceptor.JwtInterceptor;
import com.ecommerce.agent.mapper.UserMapper;
import com.ecommerce.agent.service.FileService;
import com.ecommerce.agent.user.UserStatus;
import com.ecommerce.agent.util.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class FileUploadWebMvcTest {

    @Mock
    private FileService fileService;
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
        JwtInterceptor jwtInterceptor = new JwtInterceptor(jwtUtil, userMapper, new ObjectMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(new FileController(fileService))
                .addInterceptors(jwtInterceptor)
                .build();
    }

    @Test
    void upload_withoutShopId_returns400() throws Exception {
        mockActiveUser(1L);
        String token = jwtUtil.generateToken(1L, "u1", "USER");
        MockMultipartFile file = new MockMultipartFile(
                "file", "orders.csv", "text/csv", "a,b".getBytes());

        mockMvc.perform(multipart("/api/file/upload")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upload_withShopId_returns200() throws Exception {
        mockActiveUser(1L);
        String token = jwtUtil.generateToken(1L, "u1", "USER");
        when(fileService.upload(any(), eq(10L), eq("OWN_ORDERS")))
                .thenReturn(new FileUploadResponse(99L, "orders.csv", LocalDateTime.now()));

        MockMultipartFile file = new MockMultipartFile(
                "file", "orders.csv", "text/csv", "a,b".getBytes());

        mockMvc.perform(multipart("/api/file/upload")
                        .file(file)
                        .param("shopId", "10")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fileId").value(99));
    }

    private void mockActiveUser(long id) {
        User user = new User();
        user.setId(id);
        user.setStatus(UserStatus.ACTIVE);
        when(userMapper.selectById(id)).thenReturn(user);
    }
}
