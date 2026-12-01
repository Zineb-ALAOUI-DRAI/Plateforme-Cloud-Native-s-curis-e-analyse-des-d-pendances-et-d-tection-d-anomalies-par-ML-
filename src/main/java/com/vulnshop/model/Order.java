package com.vulnshop.model;

import java.io.Serializable;

/**
 * Ligne de commande. Implémente Serializable pour la leçon A08:2025.
 * Les lignes d'une même commande partagent le même orderRef.
 */
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String orderRef;
    private Long userId;
    private String customerName;
    private String productName;
    private int quantity;
    private double total;
    private String status;
    private String createdAt;

    public Order() {}

    // Constructeur court conservé pour la compatibilité (leçon A08).
    public Order(Long id, Long userId, String productName, int quantity, double total, String status) {
        this.id = id; this.userId = userId; this.productName = productName;
        this.quantity = quantity; this.total = total; this.status = status;
    }

    public Order(Long id, String orderRef, Long userId, String customerName, String productName,
                 int quantity, double total, String status, String createdAt) {
        this.id = id; this.orderRef = orderRef; this.userId = userId; this.customerName = customerName;
        this.productName = productName; this.quantity = quantity; this.total = total;
        this.status = status; this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderRef() { return orderRef; }
    public void setOrderRef(String orderRef) { this.orderRef = orderRef; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
