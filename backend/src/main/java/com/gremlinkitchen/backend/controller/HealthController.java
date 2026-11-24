package com.gremlinkitchen.backend.controller;

import java.util.Map;

import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes a minimal, stable health contract ({@code {"status": "UP" | "DOWN"}}) to the frontend,
 * delegating to Spring Boot Actuator's internal health state without leaking its verbose format.
 */
@RestController
class HealthController {

    private final HealthEndpoint healthEndpoint;

    HealthController(HealthEndpoint healthEndpoint) {
        this.healthEndpoint = healthEndpoint;
    }

    @CrossOrigin(origins = "http://localhost:4200")
    @GetMapping("/api/health")
    ResponseEntity<Map<String, String>> health() {
        boolean serverIsHealthy = isServerHealthy();
        HttpStatus httpStatus = serverIsHealthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        String status = serverIsHealthy ? "UP" : "DOWN";

        return ResponseEntity.status(httpStatus).body(Map.of("status", status));
    }

    private boolean isServerHealthy() {
        return Status.UP.equals(healthEndpoint.health().getStatus());
    }
}
