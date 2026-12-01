package com.vulnshop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * VulnShop — boutique en ligne VOLONTAIREMENT VULNÉRABLE (lab hack & fix).
 *
 * AVERTISSEMENT : cette application contient des vulnérabilités intentionnelles
 * couvrant l'OWASP Top 10. Elle ne doit JAMAIS être exposée sur un réseau public.
 * Chaque faille existe en version /vuln (démonstration) et /fix (remédiation).
 */
@SpringBootApplication
public class VulnShopApplication {
    public static void main(String[] args) {
        SpringApplication.run(VulnShopApplication.class, args);
    }
}
