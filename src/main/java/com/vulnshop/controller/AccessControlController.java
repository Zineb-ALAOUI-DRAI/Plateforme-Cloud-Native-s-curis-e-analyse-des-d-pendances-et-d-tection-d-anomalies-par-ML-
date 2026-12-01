package com.vulnshop.controller;

import com.vulnshop.model.Order;
import com.vulnshop.model.User;
import com.vulnshop.repository.Mappers;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * A01:2025 — Broken Access Control (contrôle d'accès défaillant).
 *   - IDOR : lecture d'une commande d'autrui.
 *   - Accès fonction admin : liste des utilisateurs sans vérifier le rôle.
 * L'identité de l'appelant est simulée par l'en-tête X-User-Id (en prod : JWT/session).
 */
@RestController
@RequestMapping("/api")
public class AccessControlController {

    private final JdbcTemplate jdbc;

    public AccessControlController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---- IDOR -------------------------------------------------------------
    // VULN : aucune vérification que la commande appartient à l'appelant (CWE-639).
    @GetMapping("/orders/vuln/{id}")
    public Order orderVuln(@PathVariable Long id) {
        return fetchOrder(id);
    }

    // FIX : l'appelant ne lit que SES commandes (ou ADMIN).
    @GetMapping("/orders/fix/{id}")
    public Order orderFix(@PathVariable Long id,
                          @RequestHeader(value = "X-User-Id", required = false) Long callerId) {
        User caller = requireCaller(callerId);
        Order o = fetchOrder(id);
        boolean isAdmin = "ADMIN".equals(caller.getRole());
        if (!isAdmin && (o == null || !o.getUserId().equals(callerId))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé");
        }
        return o;
    }

    // ---- Accès fonction admin --------------------------------------------
    // VULN : expose tous les utilisateurs (et leurs mots de passe) sans contrôle de rôle.
    @GetMapping("/admin/vuln/users")
    public List<User> usersVuln() {
        return jdbc.query("SELECT * FROM users", Mappers.USER);
    }

    // FIX : réservé au rôle ADMIN, et on ne renvoie pas les secrets.
    @GetMapping("/admin/fix/users")
    public List<User> usersFix(@RequestHeader(value = "X-User-Id", required = false) Long callerId) {
        User caller = requireCaller(callerId);
        if (!"ADMIN".equals(caller.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Réservé aux administrateurs");
        }
        List<User> users = jdbc.query("SELECT * FROM users", Mappers.USER);
        users.forEach(u -> { u.setPassword(null); u.setApiToken(null); });
        return users;
    }

    // ---- Helpers ----------------------------------------------------------
    private Order fetchOrder(Long id) {
        return jdbc.query("SELECT * FROM orders WHERE id = ?", Mappers.ORDER, id)
                .stream().findFirst().orElse(null);
    }

    private User requireCaller(Long callerId) {
        if (callerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
        }
        return jdbc.query("SELECT * FROM users WHERE id = ?", Mappers.USER, callerId)
                .stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inconnu"));
    }
}
