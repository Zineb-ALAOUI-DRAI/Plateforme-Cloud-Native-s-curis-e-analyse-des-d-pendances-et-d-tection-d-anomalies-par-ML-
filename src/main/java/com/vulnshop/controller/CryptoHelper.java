package com.vulnshop.controller;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Aides cryptographiques partagées (leçon A02 + authentification A07).
 */
public final class CryptoHelper {
    private CryptoHelper() {}

    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    /** VULN A02 : hachage MD5 (rapide, sans sel) — à NE PAS utiliser pour des mots de passe. */
    public static String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** FIX A02 : hachage BCrypt (lent, salé). */
    public static String bcryptHash(String rawPassword) {
        return BCRYPT.encode(rawPassword);
    }

    /**
     * Vérifie un mot de passe.
     * - Si la valeur stockée est un hash BCrypt ($2...) -> vérification BCrypt (FIX).
     * - Sinon (seed en clair de ce lab) -> comparaison à TEMPS CONSTANT (évite l'attaque
     *   temporelle), en attendant la migration vers BCrypt.
     */
    public static boolean passwordMatches(String raw, String stored) {
        if (stored != null && stored.startsWith("$2")) {
            return BCRYPT.matches(raw, stored);
        }
        return constantTimeEquals(raw, stored);
    }

    /** FIX : comparaison à temps constant (anti timing attack). */
    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }
}
