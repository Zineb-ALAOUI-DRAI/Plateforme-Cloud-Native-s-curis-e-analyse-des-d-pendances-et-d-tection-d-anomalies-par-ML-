package com.vulnshop.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * A10:2025 — Mishandling of Exceptional Conditions (NOUVEAU dans le Top 10:2025).
 *
 * Mauvaise gestion des conditions exceptionnelles :
 *   - VULN : "fail-open" — en cas d'erreur, l'application CONTINUE comme si tout allait
 *            bien (ici elle autorise l'opération) et expose le détail de l'exception.
 *   - FIX  : "fail-closed" — en cas d'erreur, on REFUSE, on journalise côté serveur et
 *            on renvoie un message générique (aucun détail interne).
 *
 * Scénario : contrôle d'un montant de commande.
 */
@RestController
@RequestMapping("/api/process")
public class MishandlingController {

    private static final Logger log = LoggerFactory.getLogger(MishandlingController.class);
    private static final double LIMIT = 1000.0;

    // VULN : fail-open + fuite du détail d'exception.
    @GetMapping("/vuln")
    public Map<String, Object> vuln(@RequestParam String amount) {
        try {
            double a = Double.parseDouble(amount);
            return Map.of("allowed", a <= LIMIT, "amount", a);
        } catch (Exception e) {
            // On "laisse passer" en cas d'erreur, et on renvoie la trace interne.
            return Map.of("allowed", true, "error", e.toString());
        }
    }

    // FIX : fail-closed + log serveur + message générique.
    @GetMapping("/fix")
    public ResponseEntity<Map<String, Object>> fix(@RequestParam String amount) {
        try {
            double a = Double.parseDouble(amount);
            return ResponseEntity.ok(Map.of("allowed", a <= LIMIT, "amount", a));
        } catch (Exception e) {
            log.warn("Validation du montant échouée (entrée rejetée)", e);
            return ResponseEntity.badRequest().body(Map.of("allowed", false, "error", "Requête invalide"));
        }
    }
}
