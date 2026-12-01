package com.vulnshop.controller;

import com.vulnshop.model.Product;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;

/**
 * A05:2025 — Injection SQL (CWE-89).
 *   - /search : injection classique (intro) — correctif = requête paramétrée.
 *   - /sort   : injection via ORDER BY (avancée) — non corrigeable par paramétrage,
 *               correctif = liste blanche de colonnes.
 */
@RestController
@RequestMapping("/api/products")
public class SqlInjectionController {

    private final JdbcTemplate jdbc;

    public SqlInjectionController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- Intro : recherche par nom ---------------------------------------
    // VULN : entrée concaténée dans la requête.
    @GetMapping("/search/vuln")
    public List<Product> searchVuln(@RequestParam String name) {
        String sql = "SELECT * FROM products WHERE name LIKE '%" + name + "%'";
        return jdbc.query(sql, Mappers.PRODUCT);
    }

    // FIX : requête paramétrée (PreparedStatement).
    @GetMapping("/search/fix")
    public List<Product> searchFix(@RequestParam String name) {
        return jdbc.query("SELECT * FROM products WHERE name LIKE ?", Mappers.PRODUCT, "%" + name + "%");
    }

    // ---- Avancé : tri par colonne ----------------------------------------
    // VULN : le nom de colonne vient du client (un paramètre ne peut pas lier un identifiant).
    @GetMapping("/sort/vuln")
    public List<Product> sortVuln(@RequestParam String by) {
        return jdbc.query("SELECT * FROM products ORDER BY " + by, Mappers.PRODUCT);
    }

    // FIX : liste blanche stricte des colonnes autorisées.
    private static final Set<String> SORTABLE = Set.of("id", "name", "price", "stock");

    @GetMapping("/sort/fix")
    public List<Product> sortFix(@RequestParam String by) {
        String col = SORTABLE.contains(by.toLowerCase()) ? by.toLowerCase() : "id";
        return jdbc.query("SELECT * FROM products ORDER BY " + col, Mappers.PRODUCT);
    }
}
