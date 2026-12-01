package com.vulnshop.model;

public class Product {
    private Long id;
    private String name;
    private String description;
    private double price;
    private int stock;
    private String category;   // TELEPHONES / PC_GAMING / TELEVISEURS / ACCESSOIRES
    private int salesCount;
    private String icon;        // emoji (fallback si l'image ne charge pas)
    private String imageUrl;    // photo réelle du produit

    public Product() {}
    public Product(Long id, String name, String description, double price, int stock,
                   String category, int salesCount, String icon, String imageUrl) {
        this.id = id; this.name = name; this.description = description; this.price = price;
        this.stock = stock; this.category = category; this.salesCount = salesCount;
        this.icon = icon; this.imageUrl = imageUrl;
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public int getSalesCount() { return salesCount; }
    public void setSalesCount(int salesCount) { this.salesCount = salesCount; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
}
