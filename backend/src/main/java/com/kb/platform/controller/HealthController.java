package com.kb.platform.controller;

import com.kb.platform.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口：确认后端是否启动、部署后探活。
 * 同时暴露 /health 与 /api/health，前端统一走 /api 前缀。
 */
@Tag(name = "健康检查")
@RestController
public class HealthController {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${spring.application.name:kb-platform}")
    private String serviceName;

    @Operation(summary = "健康检查", description = "返回服务状态，用于探活")
    @GetMapping({"/health", "/api/health"})
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", serviceName);
        data.put("version", "1.0.0");
        data.put("timestamp", LocalDateTime.now().format(FORMATTER));
        return Result.ok(data);
    }
}
