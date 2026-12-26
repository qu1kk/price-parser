package com.example.priceparser.ingestion.service;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.service.ProductCatalogService;
import com.example.priceparser.observability.metrics.ParserMetrics;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class ProductAggregatorService {

    private static final Logger log = LoggerFactory.getLogger(ProductAggregatorService.class);

    private final ProductCatalogService catalogService;
    private final HtmlJsonProductParser parser;
    private final ParserMetrics metrics;
    private final Tracer tracer;

    private final BlockingQueue<String> taskQueue = new LinkedBlockingQueue<>(100);
    private final Set<String> processedUrls = ConcurrentHashMap.newKeySet();
    private final AtomicInteger totalScrapedCount = new AtomicInteger(0);

    private final RestTemplate restTemplate = new RestTemplate();

    private ExecutorService scraperThreadPool;
    private ScheduledExecutorService scheduler;
    private volatile boolean running = true;

    public ProductAggregatorService(ProductCatalogService catalogService,
                                    HtmlJsonProductParser parser,
                                    ParserMetrics metrics,
                                    Tracer tracer) {
        this.catalogService = catalogService;
        this.parser = parser;
        this.metrics = metrics;
        this.tracer = tracer;
    }

    @PostConstruct
    public void init() {
        ThreadFactory daemonFactory = r -> {
            Thread t = new Thread(r);
            t.setName("ScraperDaemon-" + t.threadId());
            t.setDaemon(true);
            return t;
        };
        scraperThreadPool = Executors.newFixedThreadPool(4, daemonFactory);
        for (int i = 0; i < 3; i++) {
            scraperThreadPool.submit(this::workerLoop);
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ScraperScheduler");
            t.setDaemon(true);
            return t;
        });
        // Исправлено по замечанию №9: scheduleWithFixedDelay вместо scheduleAtFixedRate
        scheduler.scheduleWithFixedDelay(this::scheduleFeedUrls, 2, 15, TimeUnit.SECONDS);
    }

    // Исправлено по замечанию №7: атомарная проверка + добавление (без race condition)
    public boolean addUrlToQueue(String url) {
        if (url == null || url.isBlank()) return false;
        if (!processedUrls.add(url)) {
            return false;
        }
        boolean offered = taskQueue.offer(url);
        if (!offered) {
            processedUrls.remove(url);
            return false;
        }
        metrics.updateQueueSize(taskQueue.size());
        return true;
    }

    public Product parseAndSaveNow(String url) {
        long startNs = System.nanoTime();
        Span rootSpan = tracer.spanBuilder("parse.product")
                .setAttribute("product.url", url)
                .startSpan();
        try (Scope scope = rootSpan.makeCurrent()) {
            String rawJson = fetchWithSpan(url);
            Product product = extractWithSpan(rawJson, url);
            Product saved = saveWithSpan(product);

            totalScrapedCount.incrementAndGet();
            metrics.incrementSuccess();
            metrics.incrementRecordsSaved(1);
            return saved;
        } catch (Exception e) {
            rootSpan.recordException(e);
            metrics.incrementErrors();
            log.warn("Ошибка парсинга {}: {}", url, e.getMessage());
            Product fallback = new Product(
                    "Fallback Product", "Fallback due to error: " + e.getMessage(),
                    99.99, "fallback", url, LocalDate.now(), List.of("fallback")
            );
            Product saved = catalogService.saveProduct(fallback);
            metrics.incrementRecordsSaved(1);
            return saved;
        } finally {
            metrics.recordDurationNanos(System.nanoTime() - startNs);
            rootSpan.end();
        }
    }

    private String fetchWithSpan(String url) {
        Span span = tracer.spanBuilder("parse.fetch").startSpan();
        try (Scope s = span.makeCurrent()) {
            if (url.startsWith("mock://")) {
                return "{\"title\":\"Mock Phone\",\"description\":\"Fast local mock item\",\"category\":\"electronics\",\"price\":499.99}";
            }
            return restTemplate.getForObject(url, String.class);
        } finally {
            span.end();
        }
    }

    private Product extractWithSpan(String rawJson, String url) {
        Span span = tracer.spanBuilder("parse.extract").startSpan();
        try (Scope s = span.makeCurrent()) {
            return parser.parse(rawJson, url);
        } finally {
            span.end();
        }
    }

    private Product saveWithSpan(Product product) {
        Span span = tracer.spanBuilder("parse.save").startSpan();
        try (Scope s = span.makeCurrent()) {
            return catalogService.saveProduct(product);
        } finally {
            span.end();
        }
    }

    private void workerLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                String url = taskQueue.poll(1, TimeUnit.SECONDS);
                metrics.updateQueueSize(taskQueue.size());
                if (url != null) {
                    parseAndSaveNow(url);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void scheduleFeedUrls() {
        for (int i = 1; i <= 5; i++) {
            addUrlToQueue("https://dummyjson.com/products/" + i);
        }
        log.info("Scheduler: queueSize={}, totalScraped={}", taskQueue.size(), totalScrapedCount.get());
    }

    public int getTotalScrapedCount() {
        return totalScrapedCount.get();
    }

    public int getQueueSize() {
        return taskQueue.size();
    }

    // Исправлено по замечанию №8: graceful shutdown вместо немедленного shutdownNow()
    @PreDestroy
    public void shutdown() {
        running = false;
        gracefulStop(scheduler, "Scheduler");
        gracefulStop(scraperThreadPool, "ScraperThreadPool");
    }

    private void gracefulStop(ExecutorService pool, String name) {
        if (pool == null) return;
        pool.shutdown();
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                log.warn("{} did not terminate gracefully, forcing shutdownNow()", name);
                pool.shutdownNow();
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}