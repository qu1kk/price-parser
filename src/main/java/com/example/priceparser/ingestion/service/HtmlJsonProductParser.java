package com.example.priceparser.ingestion.service;

import com.example.priceparser.catalog.domain.Product;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class HtmlJsonProductParser {

    // Предкомпилированные Pattern (вместо Pattern.compile на каждый вызов -> меньше аллокаций и GC)
    private static final Pattern TITLE_PATTERN = Pattern.compile("\"title\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern DESC_PATTERN = Pattern.compile("\"description\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern CAT_PATTERN = Pattern.compile("\"category\"\\s*:\\s*\"([^\"]*)\"");
    private static final Pattern PRICE_PATTERN = Pattern.compile("\"price\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");

    public Product parse(String rawJson, String url) {
        String title = extract(TITLE_PATTERN, rawJson, "Parsed Product");
        String desc = extract(DESC_PATTERN, rawJson, "No description");
        if (desc.length() > 990) desc = desc.substring(0, 990);
        String category = extract(CAT_PATTERN, rawJson, "general");
        double price = parsePrice(rawJson);
        return new Product(title, desc, price, category, url, LocalDate.now(), List.of("parsed", category));
    }

    // Медленный вариант с повторным Pattern.compile() для сравнения аллокаций/JMH
    public Product parseSlowUncompiled(String rawJson, String url) {
        String title = extractSlow("\"title\"\\s*:\\s*\"([^\"]*)\"", rawJson, "Parsed Product");
        String desc = extractSlow("\"description\"\\s*:\\s*\"([^\"]*)\"", rawJson, "No description");
        if (desc.length() > 990) desc = desc.substring(0, 990);
        String category = extractSlow("\"category\"\\s*:\\s*\"([^\"]*)\"", rawJson, "general");
        String priceStr = extractSlow("\"price\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)", rawJson, "99.99");
        double price = Double.parseDouble(priceStr);
        return new Product(title, desc, price, category, url, LocalDate.now(), List.of("parsed", category));
    }

    private String extract(Pattern pattern, String input, String fallback) {
        if (input == null) return fallback;
        Matcher m = pattern.matcher(input);
        return m.find() ? m.group(1) : fallback;
    }

    private String extractSlow(String regex, String input, String fallback) {
        if (input == null) return fallback;
        Matcher m = Pattern.compile(regex).matcher(input);
        return m.find() ? m.group(1) : fallback;
    }

    private double parsePrice(String rawJson) {
        try {
            return Double.parseDouble(extract(PRICE_PATTERN, rawJson, "99.99"));
        } catch (NumberFormatException e) {
            return 99.99;
        }
    }
}