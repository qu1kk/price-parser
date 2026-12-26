package com.example.priceparser.catalog.service;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class ProductCatalogService {

    private final ProductRepository productRepository;

    public ProductCatalogService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional
    public Product saveProduct(Product product) {
        return productRepository.save(product);
    }

    @Transactional
    public List<Product> saveAll(List<Product> products) {
        return productRepository.saveAll(products);
    }

    @Transactional(readOnly = true)
    public List<Product> getFilteredAndSortedProducts(double minPrice, String sortBy) {
        // Вместо parallelStream() на общем ForkJoinPool используется SQL с @Index и JOIN FETCH
        String sort = sortBy == null ? "price_asc" : sortBy.toLowerCase();
        return switch (sort) {
            case "price_desc" -> productRepository.findFilteredWithTagsPriceDesc(minPrice);
            case "title" -> productRepository.findFilteredWithTagsTitleAsc(minPrice);
            default -> productRepository.findFilteredWithTagsOptimized(minPrice);
        };
    }

    @Transactional
    public int seedProductsIfNeeded(int targetCount) {
        long existing = productRepository.count();
        if (existing >= targetCount) return 0;
        String[] cats = {"electronics", "smartphones", "laptops", "accessories", "home"};
        int toAdd = (int) (targetCount - existing);
        List<Product> batch = new ArrayList<>(toAdd);
        for (int i = 0; i < toAdd; i++) {
            int idx = (int) (existing + i + 1);
            batch.add(new Product(
                    "Product #" + idx,
                    "Aggregated description item " + idx + " special-token-" + (idx % 50),
                    50.0 + (idx % 500) * 3.5,
                    cats[idx % cats.length],
                    "https://dummyjson.com/products/" + ((idx % 100) + 1),
                    LocalDate.now().minusDays(idx % 30),
                    List.of("parsed", cats[idx % cats.length])
            ));
        }
        productRepository.saveAll(batch);
        return toAdd;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> compareNPlusOneVsJoinFetch(double minPrice) {
        // 1) Демонстрация N+1: 1 SELECT продуктов + N SELECT тегов
        long t0 = System.nanoTime();
        List<Product> lazy = productRepository.findFilteredLazy(minPrice);
        int lazyTagCount = 0;
        for (Product p : lazy) {
            lazyTagCount += p.getTags().size();
        }
        double nPlusOneMs = (System.nanoTime() - t0) / 1_000_000.0;

        // 2) Оптимизированный вариант: 1 SELECT с LEFT JOIN FETCH
        t0 = System.nanoTime();
        List<Product> fetched = productRepository.findFilteredWithTagsOptimized(minPrice);
        int optTagCount = 0;
        for (Product p : fetched) {
            optTagCount += p.getTags().size();
        }
        double optimizedMs = (System.nanoTime() - t0) / 1_000_000.0;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("productsFound", fetched.size());
        res.put("tagsCountLazy", lazyTagCount);
        res.put("tagsCountOptimized", optTagCount);
        res.put("nPlusOne_ms", round(nPlusOneMs));
        res.put("nPlusOne_estimatedSqlQueries", 1 + lazy.size());
        res.put("joinFetch_ms", round(optimizedMs));
        res.put("joinFetch_sqlQueries", 1);
        res.put("speedupFactor", round(nPlusOneMs / Math.max(optimizedMs, 0.001)));
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> compareIndexedVsUnindexed() {
        int runs = 10;
        long t0 = System.nanoTime();
        int unindexedHits = 0;
        for (int i = 0; i < runs; i++) {
            unindexedHits = productRepository.findByDescriptionUnindexed("special-token-7").size();
        }
        double unindexedAvgMs = (System.nanoTime() - t0) / 1_000_000.0 / runs;

        t0 = System.nanoTime();
        int indexedHits = 0;
        for (int i = 0; i < runs; i++) {
            indexedHits = productRepository.findByCategoryAndPriceGreaterThanEqual("electronics", 500.0).size();
        }
        double indexedAvgMs = (System.nanoTime() - t0) / 1_000_000.0 / runs;

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("unindexedLikeQuery_avgMs", round(unindexedAvgMs));
        res.put("unindexedHits", unindexedHits);
        res.put("indexedCategoryPriceQuery_avgMs", round(indexedAvgMs));
        res.put("indexedHits", indexedHits);
        res.put("speedupFactor", round(unindexedAvgMs / Math.max(indexedAvgMs, 0.001)));
        return res;
    }

    public long count() {
        return productRepository.count();
    }

    private double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}