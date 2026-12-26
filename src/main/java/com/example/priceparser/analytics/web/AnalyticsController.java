package com.example.priceparser.analytics.web;

import com.example.priceparser.analytics.service.PriceAnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final PriceAnalyticsService analyticsService;

    public AnalyticsController(PriceAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/complexity-bench")
    public Map<String, Object> complexityBench(@RequestParam(defaultValue = "25000") int iterations)
            throws InterruptedException {
        return analyticsService.benchmarkSyncAndComplexity(iterations);
    }
}