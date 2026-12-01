package com.vulnshop.controller;

import com.vulnshop.model.User;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A07:2025 — Défaillances d'identification et d'authentification.
 * VULN : mot de passe en clair, messages d'erreur distincts (énumération),
 *        pas d'anti-bruteforce, token prédictible.
 * FIX  : message générique, comparaison via hachage, limitation des tentatives,
 *        token aléatoire cryptographique.
 */
@RestController
@RequestMapping("/api/login")
public class AuthController {

    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Integer> failedAttempts = new ConcurrentHashMap<>();

    public AuthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- VULN -------------------------------------------------------------
    @PostMapping("/vuln")
    public Map<String, Object> loginVuln(@RequestParam String username,
                                         @RequestParam String password) {
        Map<String, Object> resp = new HashMap<>();
        List<User> found = jdbc.query("SELECT * FROM users WHERE username = ?",
                Mappers.USER, username);
        if (found.isEmpty()) {
            resp.put("error", "Utilisateur inconnu");      // VULN : énumération de comptes
            return resp;
        }
        User u = found.get(0);
        if (!u.getPassword().equals(password)) {           // VULN : comparaison en clair
            resp.put("error", "Mot de passe incorrect");   // VULN : message distinct
            return resp;
        }
        resp.put("token", u.getApiToken());                // VULN : token prédictible (token-<id>)
        resp.put("role", u.getRole());
        return resp;
    }

    // ---- FIX --------------------------------------------------------------
    @PostMapping("/fix")
    public Map<String, Object> loginFix(@RequestParam String username,
                                        @RequestParam String password) {
        Map<String, Object> resp = new HashMap<>();

        // Limitation des tentatives (anti-bruteforce) par compte.
        if (failedAttempts.getOrDefault(username, 0) >= 5) {
            resp.put("error", "Compte temporairement verrouillé. Réessayez plus tard.");
            return resp;
        }

        List<User> found = jdbc.query("SELECT * FROM users WHERE username = ?",
                Mappers.USER, username);
        boolean ok = !found.isEmpty()
                && CryptoHelper.passwordMatches(password, found.get(0).getPassword());

        if (!ok) {
            failedAttempts.merge(username, 1, Integer::sum);
            resp.put("error", "Identifiants invalides");   // FIX : message générique unique
            return resp;
        }
        failedAttempts.remove(username);
        resp.put("token", newSecureToken());               // FIX : token aléatoire
        resp.put("role", found.get(0).getRole());
        return resp;
    }

    private String newSecureToken() {
        byte[] buf = new byte[32];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }
}
