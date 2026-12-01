package com.vulnshop.controller;

import com.vulnshop.service.CommerceService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import javax.servlet.http.HttpSession;

/** Actions métier persistantes : coupons et règles tarifaires. */
@Controller
public class CommerceController {
    private final CommerceService commerce;

    public CommerceController(CommerceService commerce) {
        this.commerce = commerce;
    }

    @PostMapping("/admin/coupons/create")
    public String createCoupon(@RequestParam String code, @RequestParam String label,
                               @RequestParam double discountPercent,
                               @RequestParam(defaultValue = "0") double minimumAmount) {
        commerce.createCoupon(code, label, discountPercent, minimumAmount);
        return "redirect:/admin/promotions?couponCreated";
    }

    @PostMapping("/admin/coupons/toggle")
    public String toggleCoupon(@RequestParam long id) {
        commerce.toggleCoupon(id);
        return "redirect:/admin/promotions";
    }

    @PostMapping("/admin/pricing/publish")
    public String publishPricing(@RequestParam String promotionRule, @RequestParam String shippingRule) {
        commerce.saveSetting("promotion_rule", promotionRule);
        commerce.saveSetting("shipping_rule", shippingRule);
        return "redirect:/admin/promotions?published";
    }

    @PostMapping("/cart/coupon")
    public String applyCoupon(@RequestParam String code, HttpSession session) {
        CommerceService.Quote quote = commerce.quote(CartController.cart(session), code);
        if (quote.isCouponApplied()) {
            session.setAttribute("couponCode", quote.getCouponCode());
            return "redirect:/cart?coupon=applied";
        }
        session.removeAttribute("couponCode");
        return "redirect:/cart?coupon=invalid";
    }

    @PostMapping("/cart/coupon/remove")
    public String removeCoupon(HttpSession session) {
        session.removeAttribute("couponCode");
        return "redirect:/cart";
    }
}
