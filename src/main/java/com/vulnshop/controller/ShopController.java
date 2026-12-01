package com.vulnshop.controller;

import com.vulnshop.model.Product;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import javax.servlet.http.HttpSession;
import java.util.*;

/**
 * Vitrine de la boutique : accueil, catégories, recherche, fiche produit, à propos.
 * NB : la recherche (/search) utilise une requête concaténée = A05:2025 Injection SQL
 * (la faille vit dans une fonctionnalité réelle de la boutique).
 */
@Controller
public class ShopController {

    private final JdbcTemplate jdbc;

    // Journalisation de la recherche via Log4j2 -> Log4Shell CVE-2021-44228
    private static final org.apache.logging.log4j.Logger LOG =
            org.apache.logging.log4j.LogManager.getLogger(ShopController.class);

    public ShopController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final Map<String, String[]> CATS = new LinkedHashMap<>();
    static {
        CATS.put("TELEPHONES",  new String[]{"Téléphones", "📱"});
        CATS.put("PC_GAMING",   new String[]{"PC & Gaming", "💻"});
        CATS.put("TELEVISEURS", new String[]{"Téléviseurs", "📺"});
        CATS.put("ACCESSOIRES", new String[]{"Accessoires", "🎧"});
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("topSellers",
                jdbc.query("SELECT * FROM products ORDER BY sales_count DESC LIMIT 4", Mappers.PRODUCT));

        List<Map<String, Object>> sections = new ArrayList<>();
        for (Map.Entry<String, String[]> e : CATS.entrySet()) {
            Map<String, Object> s = new HashMap<>();
            s.put("code", e.getKey());
            s.put("label", e.getValue()[0]);
            s.put("icon", e.getValue()[1]);
            s.put("products", jdbc.query(
                    "SELECT * FROM products WHERE category = ? ORDER BY id LIMIT 4",
                    Mappers.PRODUCT, e.getKey()));
            sections.add(s);
        }
        model.addAttribute("sections", sections);
        model.addAttribute("reviews",
                jdbc.query("SELECT * FROM reviews ORDER BY id DESC LIMIT 6", Mappers.REVIEW));
        return "index";
    }

    @GetMapping("/category/{code}")
    public String category(@PathVariable String code, Model model) {
        String[] meta = CATS.getOrDefault(code, new String[]{code, "🛍️"});
        model.addAttribute("title", meta[1] + " " + meta[0]);
        model.addAttribute("products",
                jdbc.query("SELECT * FROM products WHERE category = ? ORDER BY id", Mappers.PRODUCT, code));
        return "listing";
    }

    // A05:2025 Injection SQL (concaténation) + tri dynamique OGNL + log Log4Shell : dans la vraie recherche.
    @GetMapping("/search")
    public String search(@RequestParam(defaultValue = "") String q,
                         @RequestParam(required = false) String sortBy,
                         @org.springframework.web.bind.annotation.RequestHeader(value = "User-Agent", required = false) String userAgent,
                         Model model) {
        LOG.info("Recherche '{}' (agent: {})", q, userAgent);   // q + User-Agent journalisés tels quels (Log4Shell)
        List<Product> results = jdbc.query(
                "SELECT * FROM products WHERE name LIKE '%" + q + "%' OR description LIKE '%" + q + "%'",
                Mappers.PRODUCT);
        if (sortBy != null && !sortBy.isBlank()) {               // "trier par" : expression OGNL evaluee sur le produit
            try {
                Object tree = ognl.Ognl.parseExpression(sortBy);
                results.sort(Comparator.comparing((Product pr) -> {
                    try { return String.valueOf(ognl.Ognl.getValue(tree, pr)); }
                    catch (Exception ex) { return ""; }
                }));
            } catch (Exception ignored) { }
        }
        model.addAttribute("title", "Résultats pour « " + q + " »");
        model.addAttribute("products", results);
        return "listing";
    }

    @GetMapping("/product/{id}")
    public String product(@PathVariable Long id, Model model) {
        Product p = jdbc.query("SELECT * FROM products WHERE id = ?", Mappers.PRODUCT, id)
                .stream().findFirst().orElse(null);
        model.addAttribute("product", p);
        model.addAttribute("reviews",
                jdbc.query("SELECT * FROM reviews WHERE product_id = ? ORDER BY id DESC", Mappers.REVIEW, id));
        return "product";
    }

    // A05:2025 XSS stocke : avis enregistre brut puis rendu via th:utext (vraie fonctionnalite "Laisser un avis")
    @org.springframework.web.bind.annotation.PostMapping("/reviews")
    public String addReview(@RequestParam Long productId,
                            @RequestParam String author,
                            @RequestParam String content,
                            @RequestParam(defaultValue = "5") int rating) {
        jdbc.update("INSERT INTO reviews (product_id, author, content, rating, created_at) VALUES (?,?,?,?,?)",
                productId, author, content, rating, java.time.LocalDate.now().toString());
        return "redirect:/product/" + productId;
    }

    // A06:2025 Insecure Design : "Acheter en 1 clic" fait confiance au PRIX envoye par le client (vraie fonctionnalite).
    // Connexion OBLIGATOIRE : la commande est rattachee au compte connecte.
    @org.springframework.web.bind.annotation.PostMapping("/buy")
    public String buyNow(@RequestParam Long productId,
                         @RequestParam double price,
                         @RequestParam(defaultValue = "1") int quantity,
                         HttpSession session) {
        if (AccountController.currentUser(session) == null) return "redirect:/login?next=/product/" + productId;
        Product p = jdbc.query("SELECT * FROM products WHERE id = ?", Mappers.PRODUCT, productId)
                .stream().findFirst().orElse(null);
        Long uid = AccountController.currentUserId(session);
        String customer = String.valueOf(session.getAttribute("authUser"));
        String ref = "CMD-" + java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String name = (p != null) ? p.getName() : ("product-" + productId);
        String when = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        jdbc.update("INSERT INTO orders (order_ref, user_id, customer_name, product_name, quantity, total, status, created_at) "
                        + "VALUES (?,?,?,?,?,?,?,?)",
                ref, uid, customer, name, quantity, price * quantity, "PAYE", when);
        return "redirect:/receipt/" + ref;
    }

    @GetMapping("/about")
    public String about() {
        return "about";
    }
}
