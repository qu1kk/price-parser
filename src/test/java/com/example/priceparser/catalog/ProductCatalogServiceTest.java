package com.example.priceparser.catalog;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.catalog.repository.ProductRepository;
import com.example.priceparser.catalog.service.ProductCatalogService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductCatalogServiceTest {

    @Mock
    ProductRepository repository;

    @Test
    void delegatesSortModesToOptimizedRepositoryQueries() {
        Product sample = new Product("A", "Desc", 100, "cat", "u", LocalDate.now(), List.of("t"));
        when(repository.findFilteredWithTagsOptimized(50)).thenReturn(List.of(sample));
        when(repository.findFilteredWithTagsPriceDesc(50)).thenReturn(List.of(sample));
        when(repository.findFilteredWithTagsTitleAsc(50)).thenReturn(List.of(sample));

        ProductCatalogService service = new ProductCatalogService(repository);
        assertEquals(1, service.getFilteredAndSortedProducts(50, "price_asc").size());
        assertEquals(1, service.getFilteredAndSortedProducts(50, "price_desc").size());
        assertEquals(1, service.getFilteredAndSortedProducts(50, "title").size());

        verify(repository).findFilteredWithTagsOptimized(50);
        verify(repository).findFilteredWithTagsPriceDesc(50);
        verify(repository).findFilteredWithTagsTitleAsc(50);
    }
}