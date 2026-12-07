package com.sarc.backend.web;

import java.time.OffsetDateTime;
import java.util.TimeZone;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    public record HealthResponse(
            String status,
            String service,
            String timezone,
            String timestamp
    ) {}

    @GetMapping
    public HealthResponse health() {
        return new HealthResponse(
                "UP",
                "SARC Backend",
                TimeZone.getDefault().getID(),
                OffsetDateTime.now().toString()
        );
    }
}