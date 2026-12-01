package com.vulnshop.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * A09:2025 — Carences de journalisation et d'alerte.
 *
 * Injection dans les logs / log forging (CWE-117) :
 *   - VULN : l'entrée utilisateur est journalisée telle quelle -> un attaquant
 *            peut injecter des retours à la ligne et forger de fausses entrées.
 *   - FIX  : on neutralise les CR/LF (et caractères de contrôle) avant de journaliser,
 *            et on journalise les événements de sécurité de façon structurée.
 */
@RestController
@RequestMapping("/api/log")
public class LoggingController {

    private static final Logger log = LoggerFactory.getLogger(LoggingController.class);

    // VULN : journalisation brute de l'entrée.
    @PostMapping("/vuln")
    public Map<String, Object> logVuln(@RequestParam String message) {
        log.info("Action utilisateur : " + message);   // CR/LF non neutralisés
        return Map.of("logged", message);
    }

    // FIX : neutralisation des caractères de contrôle + log paramétré.
    @PostMapping("/fix")
    public Map<String, Object> logFix(@RequestParam String message) {
        String safe = message.replaceAll("[\\r\\n\\t]", "_")
                             .replaceAll("[\\p{Cntrl}]", "");
        log.info("Action utilisateur : {}", safe);
        return Map.of("logged", safe);
    }
}
