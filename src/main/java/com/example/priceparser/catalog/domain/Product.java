package com.example.priceparser.catalog.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_price", columnList = "price"),
        @Index(name = "idx_products_category_price", columnList = "category, price"),
        @Index(name = "idx_products_title", columnList = "title")
})
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Column(length = 1000)
    private String description;

    private double price;
    private String category;
    private String url;
    private LocalDate publicationDate;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "product_tags", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "tag")
    private List<String> tags = new ArrayList<>();

    public Product() {}

    public Product(String title, String description, double price, String category,
                   String url, LocalDate publicationDate, List<String> tags) {
        this.title = title;
        this.description = description;
        this.price = price;
        this.category = category;
        this.url = url;
        this.publicationDate = publicationDate;
        this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public double getPrice() { return price; }
    public String getCategory() { return category; }
    public String getUrl() { return url; }
    public LocalDate getPublicationDate() { return publicationDate; }
    public List<String> getTags() { return tags; }
}