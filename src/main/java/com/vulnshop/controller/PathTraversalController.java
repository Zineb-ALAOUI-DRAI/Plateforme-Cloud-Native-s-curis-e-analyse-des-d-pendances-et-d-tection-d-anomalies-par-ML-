package com.vulnshop.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A05:2025 — Traversée de répertoires (CWE-22).
 *
 * Scénario : téléchargement d'une facture par nom de fichier depuis un dossier dédié.
 *   - VULN : le nom de fichier est joint au dossier sans contrôle -> "../../etc/passwd".
 *   - FIX  : on vérifie que le chemin canonique reste bien SOUS le dossier de base.
 */
@RestController
@RequestMapping("/api/invoices")
public class PathTraversalController {

    // Dossier de base des factures (créé au besoin dans le lab).
    private final File baseDir = new File("data/invoices");

    // ---- VULN -------------------------------------------------------------
    @GetMapping("/vuln")
    public ResponseEntity<String> downloadVuln(@RequestParam String file) throws Exception {
        File target = new File(baseDir, file);   // VULN : pas de validation du chemin
        if (!target.exists()) {
            return ResponseEntity.status(404).body("Fichier introuvable : " + target.getPath());
        }
        return ResponseEntity.ok(new String(Files.readAllBytes(target.toPath())));
    }

    // ---- FIX --------------------------------------------------------------
    @GetMapping("/fix")
    public ResponseEntity<String> downloadFix(@RequestParam String file) throws Exception {
        Path base = baseDir.getCanonicalFile().toPath();
        Path target = new File(baseDir, file).getCanonicalFile().toPath();
        // On refuse tout chemin qui sort du dossier de base.
        if (!target.startsWith(base)) {
            return ResponseEntity.status(403).body("Accès refusé");
        }
        if (!Files.exists(target)) {
            return ResponseEntity.status(404).body("Fichier introuvable");
        }
        return ResponseEntity.ok(new String(Files.readAllBytes(target)));
    }
}
