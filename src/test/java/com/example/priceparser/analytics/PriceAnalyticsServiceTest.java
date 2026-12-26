package com.example.priceparser.analytics;

import com.example.priceparser.analytics.service.PriceAnalyticsService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceAnalyticsServiceTest {

    @Test
    void runsComplexityBenchmarkCorrectly() throws InterruptedException {
        PriceAnalyticsService service = new PriceAnalyticsService();
        Map<String, Object> result = service.benchmarkSyncAndComplexity(1000);
        assertEquals(true, result.get("foundCheck"));
        assertTrue(result.containsKey("concurrentHashMap_ms"));
        assertTrue(result.containsKey("synchronizedMap_ms"));
    }
}