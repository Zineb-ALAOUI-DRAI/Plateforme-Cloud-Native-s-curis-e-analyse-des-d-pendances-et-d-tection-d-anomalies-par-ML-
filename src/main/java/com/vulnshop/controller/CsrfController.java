package com.vulnshop.controller;

import javax.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * A01:2025 (CSRF) — Falsification de requête intersites (CWE-352).
 *
 * Changement d'e-mail du compte (action sensible) :
 *   - VULN : aucune protection -> un site tiers peut forcer la requête.
 *   - FIX  : jeton anti-CSRF lié à la session, vérifié côté serveur.
 */
@RestController
@RequestMapping("/api/account")
public class CsrfController {

    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();

    public CsrfController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Fournit un jeton anti-CSRF stocké en session (utilisé par la version FIX).
    @GetMapping("/csrf-token")
    public Map<String, Object> token(HttpSession session) {
        byte[] b = new byte[24];
        random.nextBytes(b);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        session.setAttribute("csrf", token);
        Map<String, Object> m = new HashMap<>();
        m.put("csrfToken", token);
        return m;
    }

    // VULN : modifie l'e-mail sans vérifier d'origine ni de jeton.
    @PostMapping("/email/vuln")
    public Map<String, Object> changeEmailVuln(@RequestParam Long userId,
                                               @RequestParam String email) {
        jdbc.update("UPDATE users SET email = ? WHERE id = ?", email, userId);
        return Map.of("status", "email modifié (sans protection CSRF)");
    }

    // FIX : exige un jeton anti-CSRF valide (double vérification avec la session).
    @PostMapping("/email/fix")
    public Map<String, Object> changeEmailFix(@RequestParam Long userId,
                                              @RequestParam String email,
                                              @RequestParam String csrf,
                                              HttpSession session) {
        Object expected = session.getAttribute("csrf");
        if (expected == null || !CryptoHelper.constantTimeEquals(expected.toString(), csrf)) {
            return Map.of("error", "Jeton CSRF invalide");
        }
        jdbc.update("UPDATE users SET email = ? WHERE id = ?", email, userId);
        return Map.of("status", "email modifié");
    }
}
