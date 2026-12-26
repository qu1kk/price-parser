package com.example.priceparser.catalog.repository;

import com.example.priceparser.catalog.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // Используется для демонстрации проблемы N+1 (lazy tags)
    @Query("SELECT p FROM Product p WHERE p.price >= :minPrice ORDER BY p.price ASC")
    List<Product> findFilteredLazy(@Param("minPrice") double minPrice);

    // Оптимизированный запрос: LEFT JOIN FETCH + индекс idx_products_price
    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.tags WHERE p.price >= :minPrice ORDER BY p.price ASC")
    List<Product> findFilteredWithTagsOptimized(@Param("minPrice") double minPrice);

    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.tags WHERE p.price >= :minPrice ORDER BY p.price DESC")
    List<Product> findFilteredWithTagsPriceDesc(@Param("minPrice") double minPrice);

    @Query("SELECT DISTINCT p FROM Product p LEFT JOIN FETCH p.tags WHERE p.price >= :minPrice ORDER BY p.title ASC")
    List<Product> findFilteredWithTagsTitleAsc(@Param("minPrice") double minPrice);

    // Запрос без индекса (сравнение с индексированным полем price)
    @Query("SELECT p FROM Product p WHERE p.description LIKE CONCAT('%', :keyword, '%')")
    List<Product> findByDescriptionUnindexed(@Param("keyword") String keyword);

    List<Product> findByCategoryAndPriceGreaterThanEqual(String category, double minPrice);
}