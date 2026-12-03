package com.example.drmayday.common.controller;

import com.example.drmayday.common.dto.BaseResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @GetMapping
    public ResponseEntity<BaseResponse<Map<String, String>>> health() {
        return ResponseEntity.ok(BaseResponse.success("OK", Map.of("status", "UP")));
    }
}
