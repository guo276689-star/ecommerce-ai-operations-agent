package com.ecommerce.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TaskTrackerService {

    private static final String TASK_PREFIX = "task:";
    private static final Duration TASK_TTL = Duration.ofHours(1);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public String createTask(String type) {
        String taskId = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("taskId", taskId);
        status.put("type", type);
        status.put("status", "PENDING");
        status.put("result", null);
        status.put("error", null);
        write(taskId, status);
        return taskId;
    }

    public void updateRunning(String taskId) {
        Map<String, Object> status = read(taskId);
        if (status != null) {
            status.put("status", "RUNNING");
            write(taskId, status);
        }
    }

    public void updateCompleted(String taskId, Map<String, Object> result) {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("taskId", taskId);
        status.put("status", "COMPLETED");
        status.put("result", result);
        status.put("error", null);
        write(taskId, status);
    }

    public void updateFailed(String taskId, String error) {
        Map<String, Object> status = read(taskId);
        if (status != null) {
            status.put("status", "FAILED");
            status.put("error", error);
            write(taskId, status);
        }
    }

    public Map<String, Object> getTask(String taskId) {
        return read(taskId);
    }

    private void write(String taskId, Map<String, Object> status) {
        try {
            redisTemplate.opsForValue().set(TASK_PREFIX + taskId,
                    objectMapper.writeValueAsString(status), TASK_TTL);
        } catch (JsonProcessingException ignored) {
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> read(String taskId) {
        try {
            String json = redisTemplate.opsForValue().get(TASK_PREFIX + taskId);
            if (json == null) return null;
            return objectMapper.readValue(json, LinkedHashMap.class);
        } catch (Exception e) {
            return null;
        }
    }
}
