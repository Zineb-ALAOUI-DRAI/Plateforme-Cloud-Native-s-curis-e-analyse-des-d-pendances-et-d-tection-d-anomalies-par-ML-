package com.vulnshop.controller;

import com.vulnshop.model.Order;
import com.vulnshop.repository.Mappers;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.util.Base64;
import java.util.Map;
import java.util.Set;

/**
 * A08:2025 — Manque d'intégrité des données et du logiciel (désérialisation non sécurisée, CWE-502).
 *
 * Scénario : export/import d'une commande (format binaire).
 *   - /export/{id}     : produit un objet Order sérialisé (base64) — légitime.
 *   - /import/vuln      : désérialise N'IMPORTE quel objet (ObjectInputStream brut) -> RCE possible.
 *   - /import/fix       : ObjectInputStream durci qui n'autorise QUE la classe Order (liste blanche).
 * LAB ISOLÉ UNIQUEMENT. Aucun payload d'attaque n'est fourni ici.
 */
@RestController
@RequestMapping("/api/orders")
public class DeserializationController {

    private final JdbcTemplate jdbc;

    public DeserializationController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/export/{id}")
    public Map<String, Object> export(@PathVariable Long id) throws Exception {
        Order o = jdbc.query("SELECT * FROM orders WHERE id = ?", Mappers.ORDER, id)
                .stream().findFirst().orElse(new Order(id, 0L, "demo", 1, 0.0, "NEW"));
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(o);
        }
        return Map.of("data", Base64.getEncoder().encodeToString(bos.toByteArray()));
    }

    // VULN : désérialisation native sans restriction de type.
    @PostMapping("/import/vuln")
    public Map<String, Object> importVuln(@RequestParam String data) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(data);
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object obj = ois.readObject();               // VULN : instancie une classe arbitraire
            return Map.of("imported", obj.toString());
        }
    }

    // FIX : flux durci — seule la classe Order (et types de base) est autorisée.
    @PostMapping("/import/fix")
    public Map<String, Object> importFix(@RequestParam String data) throws Exception {
        byte[] bytes = Base64.getDecoder().decode(data);
        try (ObjectInputStream ois = new SafeObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object obj = ois.readObject();
            if (!(obj instanceof Order)) {
                return Map.of("error", "Type non autorisé");
            }
            return Map.of("imported", obj.toString());
        }
    }

    /** ObjectInputStream qui n'autorise qu'une liste blanche de classes (anti-gadget). */
    static class SafeObjectInputStream extends ObjectInputStream {
        private static final Set<String> ALLOWED = Set.of(
                "com.vulnshop.model.Order",
                "java.lang.Long", "java.lang.Integer", "java.lang.Double",
                "java.lang.Number", "java.lang.String");

        SafeObjectInputStream(InputStream in) throws IOException { super(in); }

        @Override
        protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
            if (!ALLOWED.contains(desc.getName())) {
                throw new InvalidClassException("Classe non autorisée : " + desc.getName());
            }
            return super.resolveClass(desc);
        }
    }
}
