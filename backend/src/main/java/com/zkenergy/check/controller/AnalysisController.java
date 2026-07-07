package com.zkenergy.check.controller;

import com.zkenergy.check.service.AnalysisService;
import com.zkenergy.check.service.MapService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
    private final MapService mapService;
    private final AnalysisService analysisService;

    public AnalysisController(MapService mapService, AnalysisService analysisService) {
        this.mapService = mapService;
        this.analysisService = analysisService;
    }

    @GetMapping("/monthly")
    public List<Map<String, Object>> monthly() {
        return mapService.monthlyEnergy();
    }

    @GetMapping("/hourly")
    public List<Map<String, Object>> hourly() {
        return mapService.hourlyEnergy();
    }

    @GetMapping("/summary")
    public Map<String, Object> summary(@RequestParam Map<String, String> filters) {
        return analysisService.summary(filters);
    }

    @GetMapping("/trend")
    public List<Map<String, Object>> trend(@RequestParam Map<String, String> filters) {
        return analysisService.trend(filters);
    }

    @GetMapping("/top")
    public List<Map<String, Object>> top(@RequestParam Map<String, String> filters) {
        return analysisService.top(filters);
    }

    @GetMapping("/night-weekend")
    public Map<String, Object> nightWeekend(@RequestParam Map<String, String> filters) {
        return analysisService.nightWeekend(filters);
    }

    @GetMapping("/curve")
    public List<Map<String, Object>> curve(@RequestParam Map<String, String> filters) {
        return analysisService.curve(filters);
    }
}
