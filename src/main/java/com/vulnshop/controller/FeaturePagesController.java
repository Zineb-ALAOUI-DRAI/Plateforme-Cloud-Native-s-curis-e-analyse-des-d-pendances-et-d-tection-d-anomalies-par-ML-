package com.vulnshop.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import com.vulnshop.service.CommerceService;

import javax.servlet.http.HttpSession;

/**
 * Pages d'administration et de compte qui donnent une interface aux
 * fonctionnalites deja exposees par les API de la boutique. Les traitements
 * restent dans leurs controleurs metier respectifs ; cette classe ne cree
 * aucune nouvelle API.
 */
@Controller
public class FeaturePagesController {
    private final CommerceService commerce;

    public FeaturePagesController(CommerceService commerce) {
        this.commerce = commerce;
    }

    @GetMapping("/admin/promotions")
    public String promotions(Model model) {
        model.addAttribute("coupons", commerce.coupons());
        model.addAttribute("promotionRule", commerce.setting("promotion_rule", "0"));
        model.addAttribute("shippingRule", commerce.setting("shipping_rule", "weight * 20"));
        return "admin-promotions";
    }

    @GetMapping("/admin/catalog")
    public String catalog() {
        return "admin-catalog";
    }

    @GetMapping("/admin/communications")
    public String communications() {
        return "admin-communications";
    }

    @GetMapping("/admin/reports")
    public String reports() {
        return "admin-reports";
    }

    @GetMapping("/admin/integrations")
    public String integrations() {
        return "admin-integrations";
    }

    @GetMapping("/admin/orders/transfer")
    public String orderTransfer() {
        return "admin-orders-transfer";
    }

    @GetMapping("/account/mobile-sync")
    public String mobileSync(HttpSession session) {
        if (AccountController.currentUser(session) == null) {
            return "redirect:/login?next=/account/mobile-sync";
        }
        return "account-mobile-sync";
    }
}
