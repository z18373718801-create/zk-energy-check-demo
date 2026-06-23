package com.zkenergy.check.controller;

import com.zkenergy.check.service.MapService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final MapService mapService;

    public DashboardController(MapService mapService) {
        this.mapService = mapService;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return mapService.dashboard();
    }
}
