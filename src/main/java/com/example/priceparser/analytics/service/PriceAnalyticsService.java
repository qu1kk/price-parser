package com.example.priceparser.analytics.service;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;

@Service
public class PriceAnalyticsService {

    // Бенчмарк алгоритмической сложности: ConcurrentHashMap (O(1)) vs synchronizedMap vs List (O(n))
    public Map<String, Object> benchmarkSyncAndComplexity(int iterations) throws InterruptedException {
        int threads = 4;

        long syncMapMs = runConcurrentMapTest(Collections.synchronizedMap(new HashMap<>()), threads, iterations);
        long concMapMs = runConcurrentMapTest(new ConcurrentHashMap<>(), threads, iterations);

        // O(n) поиск по списку vs O(1) поиск по HashSet
        int size = 10_000;
        List<String> list = new ArrayList<>(size);
        Set<String> set = ConcurrentHashMap.newKeySet(size);
        for (int i = 0; i < size; i++) {
            String key = "https://dummyjson.com/products/" + i;
            list.add(key);
            set.add(key);
        }

        int lookups = 2_000;
        long t0 = System.nanoTime();
        int foundList = 0;
        for (int i = 0; i < lookups; i++) {
            if (list.contains("https://dummyjson.com/products/" + (size - 1 - (i % 50)))) foundList++;
        }
        double listLookupMs = (System.nanoTime() - t0) / 1_000_000.0;

        t0 = System.nanoTime();
        int foundSet = 0;
        for (int i = 0; i < lookups; i++) {
            if (set.contains("https://dummyjson.com/products/" + (size - 1 - (i % 50)))) foundSet++;
        }
        double setLookupMs = (System.nanoTime() - t0) / 1_000_000.0;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("threads", threads);
        res.put("iterationsPerThread", iterations);
        res.put("synchronizedMap_ms", syncMapMs);
        res.put("concurrentHashMap_ms", concMapMs);
        res.put("mapSpeedup", round(syncMapMs / Math.max((double) concMapMs, 1.0)));
        res.put("listLookup_O_n_ms", round(listLookupMs));
        res.put("setLookup_O_1_ms", round(setLookupMs));
        res.put("lookupSpeedup", round(listLookupMs / Math.max(setLookupMs, 0.001)));
        res.put("foundCheck", foundList == foundSet);
        return res;
    }

    private long runConcurrentMapTest(Map<String, Integer> map, int threads, int iterations) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        long t0 = System.nanoTime();
        CountDownLatch latch = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < iterations; i++) {
                        String key = "cat-" + ((tid + i) % 100);
                        map.put(key, i);
                        map.get(key);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000;
        pool.shutdownNow();
        return elapsedMs;
    }

    private double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}