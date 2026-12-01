package com.vulnshop.controller;

import org.springframework.web.bind.annotation.*;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A05:2025 — Injection de commande (CWE-78). LAB ISOLÉ UNIQUEMENT.
 *
 * Scénario e-commerce : outil d'administration qui vérifie qu'un hôte fournisseur
 * répond (test de disponibilité).
 *   - VULN : l'entrée est concaténée dans une commande shell.
 *   - FIX  : validation stricte de l'hôte + AUCUN shell (API réseau native).
 */
@RestController
@RequestMapping("/api/admin/ping")
public class CommandInjectionController {

    // ---- VULN : construction d'une commande shell à partir de l'entrée ----
    @GetMapping("/vuln")
    public Map<String, Object> pingVuln(@RequestParam String host) throws Exception {
        Map<String, Object> m = new HashMap<>();
        // NE JAMAIS FAIRE CECI : l'entrée passe par un interpréteur shell.
        Process p = new ProcessBuilder("sh", "-c", "ping -c 1 " + host).start();
        m.put("output", readOutput(p));
        m.put("exit", p.waitFor());
        return m;
    }

    // ---- FIX : liste blanche de format + pas de shell ---------------------
    private static final Pattern HOST = Pattern.compile("^[a-zA-Z0-9.-]{1,253}$");

    @GetMapping("/fix")
    public Map<String, Object> pingFix(@RequestParam String host) {
        Map<String, Object> m = new HashMap<>();
        if (!HOST.matcher(host).matches()) {
            m.put("error", "Nom d'hôte invalide");       // rejette tout méta-caractère shell
            return m;
        }
        try {
            // Aucune commande système : résolution/joignabilité via l'API Java.
            InetAddress addr = InetAddress.getByName(host);
            m.put("host", host);
            m.put("reachable", addr.isReachable(2000));
        } catch (Exception e) {
            m.put("error", "Hôte introuvable");
        }
        return m;
    }

    private String readOutput(Process p) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
