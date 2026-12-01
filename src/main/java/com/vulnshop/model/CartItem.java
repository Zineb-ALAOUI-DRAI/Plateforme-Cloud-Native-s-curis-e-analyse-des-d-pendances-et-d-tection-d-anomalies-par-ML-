package com.vulnshop.model;

import java.io.Serializable;

/** Élément du panier (stocké en session). */
public class CartItem implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long productId;
    private String name;
    private double price;
    private int quantity;

    public CartItem() {}
    public CartItem(Long productId, String name, double price, int quantity) {
        this.productId = productId; this.name = name; this.price = price; this.quantity = quantity;
    }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getPrice() { return price; }
    public void setPrice(double price) { this.price = price; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getLineTotal() { return price * quantity; }
}
