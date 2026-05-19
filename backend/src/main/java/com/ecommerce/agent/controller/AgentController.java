package com.ecommerce.agent.controller;

import com.ecommerce.agent.annotation.RequirePro;
import com.ecommerce.agent.common.ApiResponse;
import com.ecommerce.agent.dto.AgentQueryRequest;
import com.ecommerce.agent.dto.AgentSqlRequest;
import com.ecommerce.agent.service.AgentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @RequirePro
    @PostMapping("/query")
    public ApiResponse<Map<String, Object>> query(@Valid @RequestBody AgentQueryRequest request) {
        return ApiResponse.ok(agentService.query(request.getFileId(), request.getQuestion()));
    }

    @RequirePro
    @PostMapping("/sql")
    public ApiResponse<Map<String, Object>> sql(@Valid @RequestBody AgentSqlRequest request) {
        return ApiResponse.ok(agentService.sqlQuery(request.getQuestion(), request.getFileId()));
    }
}
