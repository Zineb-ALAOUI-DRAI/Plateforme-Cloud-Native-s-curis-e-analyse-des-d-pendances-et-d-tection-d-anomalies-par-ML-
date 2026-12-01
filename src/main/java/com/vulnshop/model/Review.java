package com.vulnshop.model;

public class Review {
    private Long id;
    private Long productId;
    private String author;
    private String content;   // stocké tel quel côté VULN -> XSS stocké (A05:2025)
    private int rating;       // note /5
    private String createdAt;

    public Review() {}
    public Review(Long id, Long productId, String author, String content, int rating, String createdAt) {
        this.id = id; this.productId = productId; this.author = author;
        this.content = content; this.rating = rating; this.createdAt = createdAt;
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getStars() {
        int r = Math.max(0, Math.min(5, rating));
        return "★★★★★".substring(0, r) + "☆☆☆☆☆".substring(0, 5 - r);
    }
}
