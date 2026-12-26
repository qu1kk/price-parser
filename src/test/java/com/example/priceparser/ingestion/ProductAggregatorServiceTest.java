package com.example.priceparser.ingestion;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.service.ProductCatalogService;
import com.example.priceparser.ingestion.service.HtmlJsonProductParser;
import com.example.priceparser.ingestion.service.ProductAggregatorService;
import com.example.priceparser.observability.metrics.ParserMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.OpenTelemetry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductAggregatorServiceTest {

    @Mock
    ProductCatalogService catalogService;

    @Test
    void deduplicatesUrlAtomicallyUnderConcurrency() throws InterruptedException {
        ParserMetrics metrics = new ParserMetrics(new SimpleMeterRegistry());
        ProductAggregatorService service = new ProductAggregatorService(
                catalogService, new HtmlJsonProductParser(), metrics, OpenTelemetry.noop().getTracer("test"));

        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch latch = new CountDownLatch(20);
        AtomicInteger accepted = new AtomicInteger(0);
        for (int i = 0; i < 20; i++) {
            pool.submit(() -> {
                try {
                    if (service.addUrlToQueue("mock://same-url")) accepted.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        pool.shutdownNow();

        assertEquals(1, accepted.get(), "URL must be added exactly once atomically");
    }

    @Test
    void parsesMockUrlAndRecordsMetrics() {
        ParserMetrics metrics = new ParserMetrics(new SimpleMeterRegistry());
        Product saved = new Product("Mock Phone", "desc", 499.99, "electronics", "mock://1", LocalDate.now(), List.of("parsed"));
        when(catalogService.saveProduct(any())).thenReturn(saved);

        ProductAggregatorService service = new ProductAggregatorService(
                catalogService, new HtmlJsonProductParser(), metrics, OpenTelemetry.noop().getTracer("test"));

        Product result = service.parseAndSaveNow("mock://1");
        assertEquals("Mock Phone", result.getTitle());
        assertEquals(1.0, metrics.getSuccessCount());
        assertEquals(1.0, metrics.getRecordsSavedCount());
    }
}