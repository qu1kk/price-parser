package com.example.priceparser.catalog.web;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.service.ProductCatalogService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ProductController {

    private final ProductCatalogService catalogService;

    public ProductController(ProductCatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/answer")
    public List<Product> getAnswer(
            @RequestParam(defaultValue = "0") double minPrice,
            @RequestParam(defaultValue = "price_asc") String sortBy) {
        return catalogService.getFilteredAndSortedProducts(minPrice, sortBy);
    }

    @PostMapping("/api/products/seed")
    public Map<String, Object> seed(@RequestParam(defaultValue = "500") int count) {
        int added = catalogService.seedProductsIfNeeded(count);
        return Map.of("added", added, "totalInDb", catalogService.count());
    }

    @GetMapping("/api/products/compare-nplus1")
    public Map<String, Object> compareNPlusOne(@RequestParam(defaultValue = "1000") double minPrice) {
        return catalogService.compareNPlusOneVsJoinFetch(minPrice);
    }

    @GetMapping("/api/products/compare-index")
    public Map<String, Object> compareIndex() {
        return catalogService.compareIndexedVsUnindexed();
    }
}