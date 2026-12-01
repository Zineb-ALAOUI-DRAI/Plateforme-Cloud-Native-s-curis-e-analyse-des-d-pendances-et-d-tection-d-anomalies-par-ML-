package com.vulnshop.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

/**
 * A05:2025 — Cross-Site Scripting (XSS).
 *   - Réfléchi : l'entrée est renvoyée dans la page sans échappement.
 *   - Stocké   : l'avis produit est stocké brut puis affiché (voir product.html / th:utext).
 * Correctif : échappement contextuel de toute sortie (ici HtmlUtils.htmlEscape ;
 *             en Thymeleaf, utiliser th:text au lieu de th:utext).
 */
@Controller
public class XssController {

    private final JdbcTemplate jdbc;

    public XssController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- XSS réfléchi -----------------------------------------------------
    // VULN : q réinjecté tel quel dans le HTML.
    @GetMapping("/search/reflected/vuln")
    @ResponseBody
    public String reflectedVuln(@RequestParam(defaultValue = "") String q) {
        return "<html><body><h3>Résultats pour : " + q + "</h3></body></html>";
    }

    // FIX : échappement HTML de la sortie.
    @GetMapping("/search/reflected/fix")
    @ResponseBody
    public String reflectedFix(@RequestParam(defaultValue = "") String q) {
        return "<html><body><h3>Résultats pour : " + HtmlUtils.htmlEscape(q) + "</h3></body></html>";
    }

    // ---- XSS stocké (avis produit) ---------------------------------------
    // VULN : contenu stocké brut (affiché via th:utext dans product.html).
    @PostMapping("/reviews/vuln")
    public String reviewVuln(@RequestParam Long productId,
                             @RequestParam String author,
                             @RequestParam String content,
                             @RequestParam(defaultValue = "5") int rating) {
        jdbc.update("INSERT INTO reviews (product_id, author, content, rating, created_at) VALUES (?,?,?,?,?)",
                productId, author, content, rating, java.time.LocalDate.now().toString());
        return "redirect:/product/" + productId;
    }

    // FIX : échappement à l'enregistrement (défense en profondeur ; l'affichage doit
    // aussi échapper via th:text). On neutralise le HTML de l'auteur et du contenu.
    @PostMapping("/reviews/fix")
    public String reviewFix(@RequestParam Long productId,
                            @RequestParam String author,
                            @RequestParam String content,
                            @RequestParam(defaultValue = "5") int rating) {
        jdbc.update("INSERT INTO reviews (product_id, author, content, rating, created_at) VALUES (?,?,?,?,?)",
                productId, HtmlUtils.htmlEscape(author), HtmlUtils.htmlEscape(content), rating,
                java.time.LocalDate.now().toString());
        return "redirect:/product/" + productId;
    }
}
