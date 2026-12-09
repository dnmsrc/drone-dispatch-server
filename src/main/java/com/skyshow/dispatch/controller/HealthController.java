package com.skyshow.dispatch.controller;

import com.skyshow.dispatch.common.Result;
import com.skyshow.dispatch.dto.HealthVO;
import com.skyshow.dispatch.service.HealthService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping("/api/health")
    public Result<HealthVO> health() {
        return Result.success(new HealthVO(
                "ok",
                healthService.databaseIsAlive() ? "connected" : "unknown",
                LocalDateTime.now().toString()));
    }
}
