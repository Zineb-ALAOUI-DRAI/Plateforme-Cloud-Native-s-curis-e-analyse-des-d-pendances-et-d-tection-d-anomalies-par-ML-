package com.vulnshop.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.jdbc.core.JdbcTemplate;
import com.vulnshop.service.CommerceService;

import java.io.File;
import java.io.FileOutputStream;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;

/**
 * Fonctionnalites "metier" de la boutique qui reposent sur des dependances
 * vulnerables. L'entree est une VRAIE entree de fonctionnalite (regle de remise,
 * frais de port, modele d'e-mail, import catalogue, source de donnees, recherche
 * avancee) et non un endpoint de demonstration. Lab isole uniquement.
 */
@RestController
public class SupplyChainVulnController {
    private final JdbcTemplate jdbc;
    private final CommerceService commerce;

    public SupplyChainVulnController(JdbcTemplate jdbc, CommerceService commerce) {
        this.jdbc = jdbc;
        this.commerce = commerce;
    }

    // Moteur de regles de REMISE (groovy). Ex de regle : subtotal > 1000 ? 10 : 0
    @PostMapping("/admin/promotions/preview")
    public Map<String, Object> promo(@RequestParam String discountRule,
                                     @RequestParam(defaultValue = "1200") double subtotal) {
        try {
            groovy.lang.Binding b = new groovy.lang.Binding();
            b.setVariable("subtotal", subtotal);
            Object pct = new groovy.lang.GroovyShell(b).evaluate(discountRule);
            return Map.of("discountPercent", String.valueOf(pct));
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    // Moteur de regles de FRAIS DE PORT (mvel). Ex : weight * 4.5
    @PostMapping("/admin/shipping/preview")
    public Map<String, Object> shipping(@RequestParam String feeRule,
                                        @RequestParam(defaultValue = "2") double weight) {
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("weight", weight);
            Object fee = org.mvel2.MVEL.eval(feeRule, vars);
            return Map.of("shippingFee", String.valueOf(fee));
        } catch (Throwable e) { return Map.of("error", e.toString()); }
    }

    // KPI personnalise du tableau de bord (SpEL). Ex : 100 * 1.2
    @PostMapping("/admin/reports/compute")
    public Map<String, Object> report(@RequestParam String metric,
                                      @RequestParam(defaultValue = "Indicateur personnalisé") String name) {
        try {
            Object v = new org.springframework.expression.spel.standard.SpelExpressionParser()
                    .parseExpression(metric).getValue();
            Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM custom_reports", Long.class);
            jdbc.update("INSERT INTO custom_reports (id, name, metric, value, created_at) VALUES (?,?,?,?,?)",
                    id, name, metric, String.valueOf(v),
                    java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
            return Map.of("value", String.valueOf(v), "saved", true);
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    // Modele d'e-mail de confirmation de commande (Velocity) -> SSTI
    @PostMapping("/admin/email/preview")
    public Map<String, Object> email(@RequestParam String template) {
        try {
            org.apache.velocity.app.VelocityEngine ve = new org.apache.velocity.app.VelocityEngine();
            ve.init();
            org.apache.velocity.VelocityContext ctx = new org.apache.velocity.VelocityContext();
            ctx.put("customer", "Zineb");
            ctx.put("orderId", 1042);
            StringWriter w = new StringWriter();
            ve.evaluate(ctx, w, "order-email", template);
            return Map.of("rendered", w.toString());
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    @PostMapping("/admin/email/publish")
    public Map<String, Object> publishEmail(@RequestParam String template) {
        commerce.saveSetting("email_template", template);
        return Map.of("saved", true, "template", template);
    }

    // Import des parametres de la boutique au format YAML (snakeyaml)
    @PostMapping("/admin/settings/import")
    public Map<String, Object> settings(@RequestParam String config) {
        try {
            Object loaded = new org.yaml.snakeyaml.Yaml().load(config);
            List<String> saved = new ArrayList<>();
            if (loaded instanceof Map) {
                for (Map.Entry<?, ?> entry : ((Map<?, ?>) loaded).entrySet()) {
                    String key = String.valueOf(entry.getKey());
                    commerce.saveSetting(key, String.valueOf(entry.getValue()));
                    saved.add(key);
                }
            }
            return Map.of("savedKeys", saved, "imported", String.valueOf(loaded));
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    // Import de catalogue au format JSON (json-smart)
    @PostMapping("/admin/catalog/import")
    public Map<String, Object> importCatalog(@RequestParam String data) {
        try {
            Object parsed = net.minidev.json.JSONValue.parse(data);
            List<?> products = catalogProducts(parsed);
            int imported = 0;
            for (Object candidate : products) {
                if (!(candidate instanceof Map)) continue;
                Map<?, ?> product = (Map<?, ?>) candidate;
                String name = text(product, "name", "Produit fournisseur");
                double price = decimal(product.get("price"), 0.0);
                int stock = (int) decimal(product.get("stock"), 0.0);
                String category = text(product, "category", "ACCESSOIRES");
                Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM products", Long.class);
                jdbc.update("INSERT INTO products (id, name, description, price, stock, category, sales_count, icon, image_url) "
                                + "VALUES (?,?,?,?,?,?,0,?,?)",
                        id, name, text(product, "description", "Import fournisseur"),
                        price, stock, category, "📦", "/img/ACCESSOIRES.svg");
                imported++;
            }
            return Map.of("importedProducts", imported, "parsed", String.valueOf(parsed));
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    // Import en masse des images produits depuis une archive ZIP (commons-compress -> Zip Slip)
    @PostMapping("/admin/catalog/import-images")
    public Map<String, Object> importImages(@RequestParam("archive") MultipartFile archive) {
        List<String> written = new ArrayList<>();
        File dest = new File("uploads/catalog");
        dest.mkdirs();
        try (org.apache.commons.compress.archivers.zip.ZipArchiveInputStream zis =
                     new org.apache.commons.compress.archivers.zip.ZipArchiveInputStream(archive.getInputStream())) {
            org.apache.commons.compress.archivers.zip.ZipArchiveEntry entry;
            while ((entry = zis.getNextZipEntry()) != null) {
                if (entry.isDirectory()) continue;
                File out = new File(dest, entry.getName());   // Zip Slip : nom d'entree non valide
                out.getParentFile().mkdirs();
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    org.apache.commons.compress.utils.IOUtils.copy(zis, fos);
                }
                written.add(out.getPath());
                java.util.regex.Matcher match = java.util.regex.Pattern
                        .compile("(?:product-|p)?(\\d+)\\.[A-Za-z0-9]+$").matcher(entry.getName());
                if (match.find()) {
                    jdbc.update("UPDATE products SET image_url = ? WHERE id = ?",
                            "/uploads/catalog/" + entry.getName(), Long.parseLong(match.group(1)));
                }
            }
            return Map.of("importedFiles", written);
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    // Tester/connecter une source de donnees externe (driver MySQL) -> attaque JDBC
    @PostMapping("/admin/datasource/test")
    public Map<String, Object> datasource(@RequestParam String jdbcUrl) {
        try (Connection c = DriverManager.getConnection(jdbcUrl)) {
            boolean connected = !c.isClosed();
            saveIntegration(jdbcUrl, connected ? "Connexion réussie" : "Connexion fermée");
            return Map.of("connected", connected, "saved", true);
        } catch (Exception e) {
            saveIntegration(jdbcUrl, e.getClass().getSimpleName());
            return Map.of("error", e.toString(), "saved", true);
        }
    }

    // Recherche avancee du catalogue : filtre dynamique (commons-jxpath)
    @GetMapping("/search/advanced")
    public Map<String, Object> advanced(@RequestParam String filter) {
        try {
            Object r = org.apache.commons.jxpath.JXPathContext.newContext(new HashMap<>()).getValue(filter);
            return Map.of("match", String.valueOf(r));
        } catch (Exception e) { return Map.of("error", e.toString()); }
    }

    private List<?> catalogProducts(Object parsed) {
        if (parsed instanceof List) return (List<?>) parsed;
        if (parsed instanceof Map) {
            Object products = ((Map<?, ?>) parsed).get("products");
            if (products instanceof List) return (List<?>) products;
        }
        return Collections.emptyList();
    }

    private static double decimal(Object value, double fallback) {
        if (value instanceof Number) return ((Number) value).doubleValue();
        try { return Double.parseDouble(String.valueOf(value)); } catch (Exception ignored) { return fallback; }
    }

    private static String text(Map<?, ?> values, String key, String fallback) {
        Object value = values.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    private void saveIntegration(String jdbcUrl, String status) {
        Long id = jdbc.queryForObject("SELECT COALESCE(MAX(id),0)+1 FROM integrations", Long.class);
        jdbc.update("INSERT INTO integrations (id, name, jdbc_url, last_status, updated_at) VALUES (?,?,?,?,?)",
                id, "Source de reporting", jdbcUrl, status,
                java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
    }
}
