package com.example.priceparser.ingestion;

import com.example.priceparser.catalog.domain.Product;
import com.example.priceparser.ingestion.service.HtmlJsonProductParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HtmlJsonProductParserTest {

    private final HtmlJsonProductParser parser = new HtmlJsonProductParser();

    @Test
    void parsesValidJsonFields() {
        String json = "{\"title\":\"Phone X\",\"description\":\"Great phone\",\"category\":\"electronics\",\"price\":799.5}";
        Product p = parser.parse(json, "mock://1");
        assertEquals("Phone X", p.getTitle());
        assertEquals("electronics", p.getCategory());
        assertEquals(799.5, p.getPrice());
    }

    @Test
    void usesFallbackOnMissingFields() {
        Product p = parser.parse("{}", "mock://2");
        assertEquals("Parsed Product", p.getTitle());
        assertEquals(99.99, p.getPrice());
    }
}