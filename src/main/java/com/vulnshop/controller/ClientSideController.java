package com.vulnshop.controller;

import com.vulnshop.model.Product;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A06:2025 — Insecure Design (failles côté client) :
 *   - Contournement de restrictions / HTML tampering : le serveur fait confiance au
 *     PRIX envoyé par le client (champ caché) au lieu de le recalculer.
 *   - Filtrage côté client : des données sensibles (coût, marge) sont envoyées au
 *     navigateur en comptant sur le JS/CSS pour les masquer.
 */
@RestController
public class ClientSideController {

    private final JdbcTemplate jdbc;

    public ClientSideController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- HTML tampering / bypass : le serveur fait confiance au prix client ----
    // VULN : total calculé à partir du prix soumis par le formulaire (modifiable).
    @PostMapping("/checkout/vuln")
    public Map<String, Object> checkoutVuln(@RequestParam Long productId,
                                            @RequestParam double price,
                                            @RequestParam int quantity) {
        double total = price * quantity;               // VULN : prix non vérifié
        jdbc.update("INSERT INTO orders (user_id, product_name, quantity, total, status) VALUES (?,?,?,?,?)",
                2L, "product-" + productId, quantity, total, "NEW");
        return Map.of("productId", productId, "priceUsed", price, "total", total,
                "note", "prix accepté depuis le client (VULN)");
    }

    // FIX : le prix est TOUJOURS relu côté serveur depuis la base ; le client est ignoré.
    @PostMapping("/checkout/fix")
    public Map<String, Object> checkoutFix(@RequestParam Long productId,
                                           @RequestParam(required = false) Double price,
                                           @RequestParam int quantity) {
        if (quantity <= 0) return Map.of("error", "Quantité invalide");
        Product p = jdbc.query("SELECT * FROM products WHERE id = ?", Mappers.PRODUCT, productId)
                .stream().findFirst().orElse(null);
        if (p == null) return Map.of("error", "Produit inconnu");
        if (quantity > p.getStock()) return Map.of("error", "Stock insuffisant");
        double total = p.getPrice() * quantity;        // FIX : prix serveur
        jdbc.update("INSERT INTO orders (user_id, product_name, quantity, total, status) VALUES (?,?,?,?,?)",
                2L, p.getName(), quantity, total, "NEW");
        return Map.of("productId", productId, "priceUsed", p.getPrice(), "total", total);
    }

    // ---- Filtrage côté client -------------------------------------------------
    // VULN : on renvoie aussi le coût et la marge (données internes) au navigateur.
    @GetMapping("/api/catalog/vuln")
    public List<Map<String, Object>> catalogVuln() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Product p : jdbc.query("SELECT * FROM products", Mappers.PRODUCT)) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", p.getName());
            m.put("price", p.getPrice());
            m.put("cost", Math.round(p.getPrice() * 0.6));     // donnée interne (fuite)
            m.put("margin", Math.round(p.getPrice() * 0.4));   // donnée interne (fuite)
            out.add(m);
        }
        return out;
    }

    // FIX : on ne renvoie QUE les champs publics ; le filtrage se fait côté serveur.
    @GetMapping("/api/catalog/fix")
    public List<Map<String, Object>> catalogFix() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Product p : jdbc.query("SELECT * FROM products", Mappers.PRODUCT)) {
            Map<String, Object> m = new HashMap<>();
            m.put("name", p.getName());
            m.put("price", p.getPrice());
            out.add(m);
        }
        return out;
    }
}
