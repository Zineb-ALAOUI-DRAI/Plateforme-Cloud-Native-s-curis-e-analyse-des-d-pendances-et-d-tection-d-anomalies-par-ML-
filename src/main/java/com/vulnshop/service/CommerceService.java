package com.vulnshop.service;

import com.vulnshop.model.CartItem;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Services tarifaires réellement utilisés par le panier et le paiement. */
@Service
public class CommerceService {
    private final JdbcTemplate jdbc;

    public CommerceService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String setting(String key, String fallback) {
        List<String> values = jdbc.query("SELECT setting_value FROM shop_settings WHERE setting_key = ?",
                (rs, rowNum) -> rs.getString(1), key);
        return values.isEmpty() ? fallback : values.get(0);
    }

    public void saveSetting(String key, String value) {
        int updated = jdbc.update("UPDATE shop_settings SET setting_value = ? WHERE setting_key = ?", value, key);
        if (updated == 0) {
            jdbc.update("INSERT INTO shop_settings (setting_key, setting_value) VALUES (?,?)", key, value);
        }
    }

    public List<Map<String, Object>> coupons() {
        return jdbc.queryForList("SELECT * FROM coupons ORDER BY active DESC, id DESC");
    }

    public void createCoupon(String code, String label, double discountPercent, double minimumAmount) {
        Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM coupons", Long.class);
        jdbc.update("INSERT INTO coupons (id, code, label, discount_percent, minimum_amount, active, created_at) "
                        + "VALUES (?,?,?,?,?,?,?)",
                id, code.trim().toUpperCase(), label, discountPercent, minimumAmount, true,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
    }

    public void toggleCoupon(long id) {
        jdbc.update("UPDATE coupons SET active = NOT active WHERE id = ?", id);
    }

    public Quote quote(List<CartItem> items, String couponCode) {
        double subtotal = items.stream().mapToDouble(CartItem::getLineTotal).sum();
        double autoPercent = percent(evaluatePromotion(subtotal));
        Map<String, Object> coupon = activeCoupon(couponCode, subtotal);
        double couponPercent = coupon == null ? 0.0 : ((Number) coupon.get("DISCOUNT_PERCENT")).doubleValue();
        double totalPercent = Math.min(90.0, autoPercent + couponPercent);
        double discount = subtotal * totalPercent / 100.0;
        double net = subtotal - discount;
        double weight = items.stream().mapToInt(CartItem::getQuantity).sum() * 0.8;
        double shipping = Math.max(0.0, evaluateShipping(weight, net));
        return new Quote(subtotal, autoPercent, couponPercent,
                coupon == null ? null : String.valueOf(coupon.get("CODE")), discount, shipping, net + shipping);
    }

    private Map<String, Object> activeCoupon(String code, double subtotal) {
        if (code == null || code.isBlank()) return null;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM coupons WHERE UPPER(code) = ? AND active = TRUE AND minimum_amount <= ?",
                code.trim().toUpperCase(), subtotal);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private double evaluatePromotion(double subtotal) {
        try {
            groovy.lang.Binding binding = new groovy.lang.Binding();
            binding.setVariable("subtotal", subtotal);
            Object value = new groovy.lang.GroovyShell(binding)
                    .evaluate(setting("promotion_rule", "0"));
            return number(value);
        } catch (Throwable ignored) {
            // Throwable : des dépendances anciennes (ex. MVEL 2.4.4) lèvent une Error
            // (NoClassDefFoundError) à l'initialisation sous un JDK récent ; on ne casse pas la page.
            return 0.0;
        }
    }

    private double evaluateShipping(double weight, double subtotal) {
        try {
            Map<String, Object> variables = new HashMap<>();
            variables.put("weight", weight);
            variables.put("subtotal", subtotal);
            Object value = org.mvel2.MVEL.eval(setting("shipping_rule", "weight * 20"), variables);
            return number(value);
        } catch (Throwable ignored) {
            // Throwable : des dépendances anciennes (ex. MVEL 2.4.4) lèvent une Error
            // (NoClassDefFoundError) à l'initialisation sous un JDK récent ; on ne casse pas la page.
            return 0.0;
        }
    }

    private static double number(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : Double.parseDouble(String.valueOf(value));
    }

    private static double percent(double value) {
        return Math.max(0.0, Math.min(90.0, value));
    }

    public static class Quote {
        private final double subtotal, automaticPercent, couponPercent, discount, shipping, total;
        private final String couponCode;

        public Quote(double subtotal, double automaticPercent, double couponPercent, String couponCode,
                     double discount, double shipping, double total) {
            this.subtotal = subtotal;
            this.automaticPercent = automaticPercent;
            this.couponPercent = couponPercent;
            this.couponCode = couponCode;
            this.discount = discount;
            this.shipping = shipping;
            this.total = total;
        }
        public double getSubtotal() { return subtotal; }
        public double getAutomaticPercent() { return automaticPercent; }
        public double getCouponPercent() { return couponPercent; }
        public String getCouponCode() { return couponCode; }
        public double getDiscount() { return discount; }
        public double getShipping() { return shipping; }
        public double getTotal() { return total; }
        public boolean isCouponApplied() { return couponCode != null; }
    }
}
