package com.vulnshop.controller;

import com.vulnshop.model.Order;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * Espace client : inscription, tableau de bord, commandes, profil.
 *
 * Failles réelles (via de vraies fonctionnalités, pas des endpoints de démo) :
 *  - A01:2025 Broken Access Control / IDOR : GET /account/order/{id} lit N'IMPORTE quelle
 *    commande par son id, sans vérifier qu'elle appartient au client connecté.
 *  - A01/A06 Escalade de privilèges (mass assignment) : POST /register fait confiance au
 *    paramètre "role" -> un attaquant peut se créer un compte ADMIN.
 *  - A05:2025 Injection SQL : le contrôle d'unicité du username concatène l'entrée.
 *  - A04:2025 : mot de passe stocké en clair, token prédictible.
 *  - A05:2025 XSS stocké : le champ "bio" est enregistré brut puis rendu via th:utext
 *    dans l'espace admin (vraie feature "profil client").
 *  - A01 SSRF : "vérifier l'image de profil" fait une requête serveur vers l'URL fournie.
 */
@Controller
public class AccountController {

    private final JdbcTemplate jdbc;

    public AccountController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ----- helpers session -------------------------------------------------
    static String currentUser(HttpSession s) {
        Object u = s.getAttribute("authUser");
        return u == null ? null : u.toString();
    }

    static Long currentUserId(HttpSession s) {
        Object v = s.getAttribute("authUserId");
        return (v instanceof Number) ? ((Number) v).longValue() : null;
    }

    private Map<String, Object> loadUser(Long id) {
        if (id == null) return null;
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM users WHERE id = ?", id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    // ====================== INSCRIPTION ===================================
    @GetMapping("/register")
    public String registerForm(@RequestParam(required = false) String next,
                               @RequestParam(required = false) String error, Model model) {
        if (error != null) model.addAttribute("message", "Ce nom d'utilisateur est déjà pris.");
        model.addAttribute("next", next == null ? "" : next);
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam(required = false, defaultValue = "") String email,
                           @RequestParam(required = false, defaultValue = "") String displayName,
                           @RequestParam(required = false, defaultValue = "USER") String role, // A01/A06 : rôle piloté par le client
                           @RequestParam(required = false) String next,
                           HttpSession session) {
        // A05:2025 SQLi : contrôle d'unicité par concaténation (comme le vrai /login).
        List<Map<String, Object>> existing =
                jdbc.queryForList("SELECT id FROM users WHERE username = '" + username + "'");
        if (!existing.isEmpty()) {
            return "redirect:/register?error";
        }

        Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM users", Long.class);
        String display = (displayName == null || displayName.isBlank()) ? username : displayName;
        // A04:2025 : mot de passe en clair + token prédictible (token-<id>).
        jdbc.update("INSERT INTO users (id, username, password, role, email, api_token, display_name, created_at) " +
                        "VALUES (?,?,?,?,?,?,?,?)",
                id, username, password, role, email, "token-" + id, display,
                java.time.LocalDate.now().toString());

        // Connexion automatique après inscription.
        session.setAttribute("authUser", username);
        session.setAttribute("authRole", role);
        session.setAttribute("authUserId", id);
        if (next != null && next.startsWith("/")) return "redirect:" + next;
        return "redirect:/account";
    }

    // ====================== ESPACE CLIENT =================================
    @GetMapping("/account")
    public String account(HttpSession session, Model model) {
        if (currentUser(session) == null) return "redirect:/login?next=/account";
        Long uid = currentUserId(session);
        model.addAttribute("me", loadUser(uid));
        model.addAttribute("orders",
                jdbc.query("SELECT * FROM orders WHERE user_id = ? ORDER BY id DESC", Mappers.ORDER, uid));
        return "account";
    }

    @GetMapping("/account/orders")
    public String orders(HttpSession session, Model model) {
        if (currentUser(session) == null) return "redirect:/login?next=/account/orders";
        Long uid = currentUserId(session);
        model.addAttribute("orders",
                jdbc.query("SELECT * FROM orders WHERE user_id = ? ORDER BY id DESC", Mappers.ORDER, uid));
        return "account-orders";
    }

    // A01:2025 IDOR : lecture d'une commande par id, SANS contrôle de propriété.
    // Un client peut lire la commande d'un autre en changeant l'id (ex. /account/order/3).
    @GetMapping("/account/order/{id}")
    public String orderDetail(@PathVariable Long id, HttpSession session, Model model) {
        if (currentUser(session) == null) return "redirect:/login?next=/account/orders";
        Order line = jdbc.query("SELECT * FROM orders WHERE id = ?", Mappers.ORDER, id)
                .stream().findFirst().orElse(null);
        if (line == null) {
            model.addAttribute("lines", java.util.Collections.emptyList());
            model.addAttribute("ref", "introuvable");
            return "account-order";
        }
        List<Order> lines = jdbc.query("SELECT * FROM orders WHERE order_ref = ? ORDER BY id",
                Mappers.ORDER, line.getOrderRef());
        model.addAttribute("lines", lines);
        model.addAttribute("ref", line.getOrderRef());
        model.addAttribute("customer", line.getCustomerName());
        model.addAttribute("date", line.getCreatedAt());
        model.addAttribute("total", lines.stream().mapToDouble(Order::getTotal).sum());
        return "account-order";
    }

    // ====================== PROFIL ========================================
    @GetMapping("/account/profile")
    public String profileForm(HttpSession session, Model model,
                              @RequestParam(required = false) String saved) {
        if (currentUser(session) == null) return "redirect:/login?next=/account/profile";
        model.addAttribute("me", loadUser(currentUserId(session)));
        if (saved != null) model.addAttribute("info", "Profil mis à jour.");
        return "profile";
    }

    @PostMapping("/account/profile")
    public String updateProfile(@RequestParam(required = false, defaultValue = "") String displayName,
                                @RequestParam(required = false, defaultValue = "") String email,
                                @RequestParam(required = false, defaultValue = "") String phone,
                                @RequestParam(required = false, defaultValue = "") String address,
                                @RequestParam(required = false, defaultValue = "") String avatarUrl,
                                @RequestParam(required = false, defaultValue = "") String bio, // stocké brut => XSS stocké côté admin
                                HttpSession session) {
        if (currentUser(session) == null) return "redirect:/login?next=/account/profile";
        Long uid = currentUserId(session);
        jdbc.update("UPDATE users SET display_name=?, email=?, phone=?, address=?, avatar_url=?, bio=? WHERE id=?",
                displayName, email, phone, address, avatarUrl, bio, uid);
        return "redirect:/account/profile?saved";
    }

    // A01 SSRF : "vérifier l'image de profil" -> requête serveur vers l'URL fournie par l'utilisateur.
    @PostMapping("/account/profile/check-avatar")
    @ResponseBody
    public Map<String, Object> checkAvatar(@RequestParam String url) {
        Map<String, Object> m = new java.util.HashMap<>();
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(2000);
            c.setReadTimeout(2000);
            m.put("status", c.getResponseCode());
            m.put("contentType", c.getContentType());
            m.put("contentLength", c.getContentLength());
        } catch (Exception e) {
            m.put("error", e.getMessage());
        }
        return m;
    }
}
