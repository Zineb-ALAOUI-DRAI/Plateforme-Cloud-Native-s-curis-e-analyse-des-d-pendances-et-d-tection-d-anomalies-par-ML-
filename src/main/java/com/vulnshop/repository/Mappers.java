package com.vulnshop.repository;

import com.vulnshop.model.*;
import org.springframework.jdbc.core.RowMapper;

/** RowMappers réutilisables (accès données via JdbcTemplate). */
public final class Mappers {
    private Mappers() {}

    public static final RowMapper<User> USER = (rs, i) -> new User(
            rs.getLong("id"), rs.getString("username"), rs.getString("password"),
            rs.getString("role"), rs.getString("email"), rs.getString("api_token"));

    public static final RowMapper<Product> PRODUCT = (rs, i) -> new Product(
            rs.getLong("id"), rs.getString("name"), rs.getString("description"),
            rs.getDouble("price"), rs.getInt("stock"), rs.getString("category"),
            rs.getInt("sales_count"), rs.getString("icon"), rs.getString("image_url"));

    public static final RowMapper<Review> REVIEW = (rs, i) -> new Review(
            rs.getLong("id"), rs.getLong("product_id"), rs.getString("author"),
            rs.getString("content"), rs.getInt("rating"), rs.getString("created_at"));

    public static final RowMapper<Order> ORDER = (rs, i) -> new Order(
            rs.getLong("id"), rs.getString("order_ref"), rs.getLong("user_id"),
            rs.getString("customer_name"), rs.getString("product_name"), rs.getInt("quantity"),
            rs.getDouble("total"), rs.getString("status"), rs.getString("created_at"));
}
