package com.vulnshop.config;

import com.vulnshop.service.CommerceService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Rend le message de boutique publié visible dans toute l'interface. */
@ControllerAdvice
public class StoreModelAdvice {
    private final CommerceService commerce;

    public StoreModelAdvice(CommerceService commerce) {
        this.commerce = commerce;
    }

    @ModelAttribute("storeAnnouncement")
    public String storeAnnouncement() {
        try { return commerce.setting("store_announcement", "Livraison à Casablanca · Paiement simulé (lab de sécurité)"); }
        catch (Exception ignored) { return "Livraison à Casablanca · Paiement simulé (lab de sécurité)"; }
    }
}
