package com.vulnshop.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * A02:2025 — Mauvaise configuration de sécurité.
 *
 * Rappel : une grande partie de A05 est dans application.yml (console H2 ouverte,
 * tous les endpoints Actuator exposés, stack traces renvoyées). Ici on illustre
 * la DIVULGATION d'informations via un endpoint "debug" laissé en production.
 */
@RestController
@RequestMapping("/api/debug")
public class MisconfigController {

    @Value("${app.crypto.aes-key}") private String aesKey;
    @Value("${app.jwt.secret}")     private String jwtSecret;
    @Value("${spring.datasource.url}") private String dbUrl;

    // VULN : expose la configuration sensible (secrets, URL BD, variables d'env).
    @GetMapping("/vuln")
    public Map<String, Object> debugVuln() {
        Map<String, Object> m = new HashMap<>();
        m.put("aesKey", aesKey);
        m.put("jwtSecret", jwtSecret);
        m.put("dbUrl", dbUrl);
        m.put("env", System.getenv());     // fuite massive
        return m;
    }

    // FIX : endpoint de debug supprimé en prod ; on ne renvoie rien de sensible.
    @GetMapping("/fix")
    public Map<String, Object> debugFix() {
        Map<String, Object> m = new HashMap<>();
        m.put("status", "ok");             // aucune donnée sensible
        return m;
    }
}
