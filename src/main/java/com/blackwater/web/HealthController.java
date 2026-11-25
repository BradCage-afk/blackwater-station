package com.blackwater.web;

import org.springframework.web.bind.annotation.*;

@RestController
class HealthController {
    @GetMapping("/healthz")
    String health() {
        return "ok";
    }
}
