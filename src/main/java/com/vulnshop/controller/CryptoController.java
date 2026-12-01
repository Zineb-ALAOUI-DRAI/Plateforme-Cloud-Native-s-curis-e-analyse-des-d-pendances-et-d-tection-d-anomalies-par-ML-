package com.vulnshop.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * A04:2025 — Défaillances cryptographiques.
 *   1) Stockage de mot de passe : MD5 (vuln) vs BCrypt (fix).
 *   2) Chiffrement symétrique   : AES/ECB + clé en dur (vuln) vs AES/GCM + IV aléatoire (fix).
 *   3) Attaque temporelle       : String.equals (vuln) vs comparaison temps constant (fix).
 */
@RestController
@RequestMapping("/api/crypto")
public class CryptoController {

    @Value("${app.crypto.aes-key}")
    private String aesKey;          // VULN : clé en dur dans la config
    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private final SecureRandom random = new SecureRandom();

    // ---- 1) Stockage de mot de passe -------------------------------------
    @PostMapping("/store/vuln")
    public Map<String, Object> storeVuln(@RequestParam String password) {
        Map<String, Object> m = new HashMap<>();
        m.put("algo", "MD5 (non salé)");
        m.put("stored", CryptoHelper.md5(password));   // VULN : rapide, cassable par rainbow table
        return m;
    }

    @PostMapping("/store/fix")
    public Map<String, Object> storeFix(@RequestParam String password) {
        Map<String, Object> m = new HashMap<>();
        m.put("algo", "BCrypt (salé, lent)");
        m.put("stored", CryptoHelper.bcryptHash(password));
        return m;
    }

    // ---- 2) Chiffrement symétrique ---------------------------------------
    // VULN : AES en mode ECB (révèle les motifs) + clé statique en dur.
    @PostMapping("/encrypt/vuln")
    public Map<String, Object> encryptVuln(@RequestParam String plaintext) throws Exception {
        Cipher c = Cipher.getInstance("AES/ECB/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey.getBytes(StandardCharsets.UTF_8), "AES"));
        byte[] ct = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> m = new HashMap<>();
        m.put("mode", "AES/ECB (clé en dur)");
        m.put("ciphertext", Base64.getEncoder().encodeToString(ct));
        return m;
    }

    // FIX : AES/GCM (authentifié) + IV aléatoire par message. (Clé : à sortir vers Vault.)
    @PostMapping("/encrypt/fix")
    public Map<String, Object> encryptFix(@RequestParam String plaintext) throws Exception {
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(aesKey.getBytes(StandardCharsets.UTF_8), "AES"),
                new GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
        Map<String, Object> m = new HashMap<>();
        m.put("mode", "AES/GCM (IV aléatoire)");
        m.put("iv", Base64.getEncoder().encodeToString(iv));
        m.put("ciphertext", Base64.getEncoder().encodeToString(ct));
        return m;
    }

    // ---- 3) Attaque temporelle -------------------------------------------
    // VULN : String.equals renvoie dès le 1er octet différent -> fuite de timing.
    @PostMapping("/verify-token/vuln")
    public Map<String, Object> verifyVuln(@RequestParam String token) {
        Map<String, Object> m = new HashMap<>();
        m.put("valid", jwtSecret.equals(token));
        return m;
    }

    // FIX : comparaison à temps constant.
    @PostMapping("/verify-token/fix")
    public Map<String, Object> verifyFix(@RequestParam String token) {
        Map<String, Object> m = new HashMap<>();
        m.put("valid", CryptoHelper.constantTimeEquals(jwtSecret, token));
        return m;
    }
}
