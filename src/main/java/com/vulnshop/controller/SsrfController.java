package com.vulnshop.controller;

import org.springframework.web.bind.annotation.*;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * A01:2025 (SSRF, fusionné dans Broken Access Control) — Falsification de requête côté serveur (CWE-918). LAB ISOLÉ UNIQUEMENT.
 *
 * Scénario : importer l'image d'un produit depuis une URL fournie par le marchand.
 *   - /fetch/vuln : le serveur requête l'URL telle quelle -> accès au réseau interne possible.
 *   - /fetch/fix  : schéma http/https imposé + blocage des adresses internes/privées.
 * On ne renvoie que le statut et la taille (démonstration, pas un proxy générique).
 */
@RestController
@RequestMapping("/api/product-image")
public class SsrfController {

    // VULN : aucune validation de l'URL/destination.
    @GetMapping("/fetch/vuln")
    public Map<String, Object> fetchVuln(@RequestParam String url) {
        Map<String, Object> m = new HashMap<>();
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(2000);
            c.setReadTimeout(2000);
            m.put("status", c.getResponseCode());
            m.put("contentLength", c.getContentLength());
        } catch (Exception e) {
            m.put("error", e.getMessage());
        }
        return m;
    }

    // FIX : schéma autorisé + refus des adresses internes (loopback, privées, lien-local, any).
    @GetMapping("/fetch/fix")
    public Map<String, Object> fetchFix(@RequestParam String url) {
        Map<String, Object> m = new HashMap<>();
        try {
            URL u = new URL(url);
            if (!u.getProtocol().equals("http") && !u.getProtocol().equals("https")) {
                m.put("error", "Schéma non autorisé");
                return m;
            }
            InetAddress addr = InetAddress.getByName(u.getHost());
            if (addr.isLoopbackAddress() || addr.isSiteLocalAddress()
                    || addr.isAnyLocalAddress() || addr.isLinkLocalAddress()) {
                m.put("error", "Destination interne refusée");   // bloque 127.0.0.1, 10.x, 169.254.x, ...
                return m;
            }
            HttpURLConnection c = (HttpURLConnection) u.openConnection();
            c.setConnectTimeout(2000);
            c.setReadTimeout(2000);
            c.setInstanceFollowRedirects(false);     // évite le contournement par redirection
            m.put("status", c.getResponseCode());
            m.put("contentLength", c.getContentLength());
        } catch (Exception e) {
            m.put("error", e.getMessage());
        }
        return m;
    }
}
