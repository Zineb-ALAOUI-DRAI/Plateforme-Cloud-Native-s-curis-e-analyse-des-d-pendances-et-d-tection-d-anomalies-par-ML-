package com.vulnshop.controller;

import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.vulnshop.model.Product;

import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final JdbcTemplate jdbc;

    public AdminController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("products",
                jdbc.query("SELECT * FROM products ORDER BY id", Mappers.PRODUCT));
        model.addAttribute("orderCount",
                jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class));
        model.addAttribute("revenue",
                jdbc.queryForObject("SELECT COALESCE(SUM(total),0) FROM orders", Double.class));
        model.addAttribute("stockValue",
                jdbc.queryForObject("SELECT COALESCE(SUM(price*stock),0) FROM products", Double.class));
        model.addAttribute("customerCount",
                jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
        model.addAttribute("customReports",
                jdbc.queryForList("SELECT * FROM custom_reports ORDER BY id DESC LIMIT 4"));
        return "admin";
    }

    @PostMapping("/product/add")
    public String add(@RequestParam String name,
                      @RequestParam String description,
                      @RequestParam double price,
                      @RequestParam int stock,
                      @RequestParam String category,
                      @RequestParam(defaultValue = "📦") String icon,
                      @RequestParam(defaultValue = "") String imageUrl) {
        Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM products", Long.class);
        String url = (imageUrl == null || imageUrl.isBlank())
                ? "https://loremflickr.com/400/320/" + category + "?lock=" + id
                : imageUrl;
        jdbc.update("INSERT INTO products (id, name, description, price, stock, category, sales_count, icon, image_url) "
                        + "VALUES (?,?,?,?,?,?,0,?,?)",
                id, name, description, price, stock, category, icon, url);
        return "redirect:/admin";
    }

        @GetMapping("/product/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        Product p = jdbc.query("SELECT * FROM products WHERE id = ?", Mappers.PRODUCT, id)
                .stream().findFirst().orElse(null);
        if (p == null) return "redirect:/admin";
        model.addAttribute("product", p);
        return "admin-edit";
    }

    @PostMapping("/product/update")
    public String update(@RequestParam Long id,
                         @RequestParam String name,
                         @RequestParam String description,
                         @RequestParam double price,
                         @RequestParam int stock,
                         @RequestParam String category,
                         @RequestParam(defaultValue = "📦") String icon,
                         @RequestParam(defaultValue = "") String imageUrl) {
        jdbc.update("UPDATE products SET name=?, description=?, price=?, stock=?, category=?, icon=?, image_url=? WHERE id=?",
                name, description, price, stock, category, icon, imageUrl, id);
        return "redirect:/admin";
    }

    @PostMapping("/product/stock")
    public String updateStock(@RequestParam Long id, @RequestParam int stock) {
        jdbc.update("UPDATE products SET stock = ? WHERE id = ?", stock, id);
        return "redirect:/admin";
    }

    @PostMapping("/product/delete")
    public String delete(@RequestParam Long id) {
        jdbc.update("DELETE FROM products WHERE id = ?", id);
        return "redirect:/admin";
    }

    // ================= GESTION DES CLIENTS (CRM admin) =================
    // Vraie fonctionnalité d'administration : consulter la base clients.
    // A05:2025 Injection SQL : le filtre de recherche "q" est concaténé dans la requête
    //   -> UNION / boolean-based pour dumper la table users (mots de passe en clair).
    // A04:2025 / Data Security : la fiche expose les PII (mot de passe en clair, token API).
    @GetMapping("/customers")
    public String customers(@RequestParam(required = false, defaultValue = "") String q, Model model) {
        String sql = "SELECT * FROM users";
        if (q != null && !q.isBlank()) {
            // A05:2025 SQLi : entrée concaténée telle quelle.
            sql += " WHERE username LIKE '%" + q + "%' OR email LIKE '%" + q + "%'"
                 + " OR display_name LIKE '%" + q + "%'";
        }
        sql += " ORDER BY id";
        List<Map<String, Object>> customers = jdbc.queryForList(sql);
        model.addAttribute("customers", customers);
        model.addAttribute("q", q == null ? "" : q);
        return "admin-customers";
    }

    // Fiche client détaillée (PII + commandes). 'bio' est rendue via th:utext => XSS stocké
    // déposé par le client via /account/profile (vraie feature "profil").
    @GetMapping("/customer/{id}")
    public String customer(@PathVariable Long id, Model model) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM users WHERE id = ?", id);
        model.addAttribute("customer", rows.isEmpty() ? null : rows.get(0));
        model.addAttribute("orders",
                jdbc.query("SELECT * FROM orders WHERE user_id = ? ORDER BY id DESC", Mappers.ORDER, id));
        return "admin-customer";
    }

    // ================= BOÎTE DE RÉCEPTION SUPPORT =================
    // A05:2025 XSS stocké : les messages de contact sont rendus bruts (th:utext).
    @GetMapping("/messages")
    public String messages(Model model) {
        model.addAttribute("messages",
                jdbc.queryForList("SELECT * FROM contact_messages ORDER BY id DESC"));
        return "admin-messages";
    }

    // A01:2025 SSRF -- "Importer l'image produit depuis une URL" (vraie fonctionnalite admin)
    @PostMapping("/product/fetch-image")
    @ResponseBody
    public java.util.Map<String, Object> fetchImage(@RequestParam String url) {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(2000); c.setReadTimeout(2000);
            m.put("status", c.getResponseCode());
            m.put("contentLength", c.getContentLength());
        } catch (Exception e) { m.put("error", e.getMessage()); }
        return m;
    }

    // A05:2025 Injection de commande -- "Tester la disponibilite d'un fournisseur" (vraie fonctionnalite admin)
    @PostMapping("/supplier/ping")
    @ResponseBody
    public java.util.Map<String, Object> supplierPing(@RequestParam String host) throws Exception {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        Process p = new ProcessBuilder("sh", "-c", "ping -c 1 " + host).start();
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(p.getInputStream(), java.nio.charset.StandardCharsets.UTF_8))) {
            String line; while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        m.put("output", sb.toString());
        m.put("exit", p.waitFor());
        return m;
    }
}
