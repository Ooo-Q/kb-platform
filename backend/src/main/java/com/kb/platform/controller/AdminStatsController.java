package com.kb.platform.controller;

import com.kb.platform.common.Result;
import com.kb.platform.dto.AdminStatsVO;
import com.kb.platform.service.AdminStatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台统计接口（仅 ADMIN）。
 */
@Tag(name = "数据概览（ADMIN）")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final AdminStatsService adminStatsService;

    @Operation(summary = "数据概览", description = "用户数 / 知识库数 / 文档数 / 问答数")
    @GetMapping
    public Result<AdminStatsVO> stats() {
        return Result.ok(adminStatsService.stats());
    }
}
