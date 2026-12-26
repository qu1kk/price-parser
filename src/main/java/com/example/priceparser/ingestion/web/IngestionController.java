package com.example.priceparser.ingestion.web;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.service.ProductCatalogService;
import com.example.priceparser.ingestion.service.ProductAggregatorService;
import com.example.priceparser.observability.metrics.ParserMetrics;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class IngestionController {

    private final ProductAggregatorService aggregatorService;
    private final ProductCatalogService catalogService;
    private final ParserMetrics metrics;

    public IngestionController(ProductAggregatorService aggregatorService,
                               ProductCatalogService catalogService,
                               ParserMetrics metrics) {
        this.aggregatorService = aggregatorService;
        this.catalogService = catalogService;
        this.metrics = metrics;
    }

    @PostMapping("/parse")
    public Map<String, Object> enqueueUrl(@RequestBody Map<String, String> body) {
        String url = body.getOrDefault("url", "mock://item");
        boolean added = aggregatorService.addUrlToQueue(url);
        return Map.of("url", url, "queued", added, "queueSize", aggregatorService.getQueueSize());
    }

    @PostMapping("/parse/sync")
    public Product parseSync(@RequestParam(defaultValue = "mock://item-1") String url) {
        return aggregatorService.parseAndSaveNow(url);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("status", "UP");
        map.put("totalScrapedInSession", aggregatorService.getTotalScrapedCount());
        map.put("totalRecordsInDb", catalogService.count());
        map.put("queueSize", aggregatorService.getQueueSize());
        map.put("parsingSuccess", metrics.getSuccessCount());
        map.put("parsingErrors", metrics.getErrorCount());
        map.put("recordsSavedMetric", metrics.getRecordsSavedCount());
        return map;
    }
}