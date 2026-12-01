package com.vulnshop.controller;

import com.alibaba.fastjson.JSON;
import com.google.common.base.Joiner;
import org.apache.commons.beanutils.BeanUtils;
import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.text.StringSubstitutor;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.Security;
import java.util.*;

/**
 * Fonctionnalites boutique s'appuyant sur des dependances vulnerables, avec de
 * VRAIES entrees metier :
 *  - commons-text      : libelle de coupon personnalise ${...}         -> Text4Shell
 *  - fastjson          : synchronisation du panier (appli mobile)      -> autotype
 *  - bouncycastle      : tokenisation d'une carte de paiement
 *  - commons-beanutils : mise a jour rapide d'un produit (form -> bean)-> CVE-2019-10086
 *  (guava + commons-collections reellement appeles dans la synchro panier)
 */
@RestController
public class ExtraVulnController {

    static { Security.addProvider(new BouncyCastleProvider()); }

    // Libelle de coupon personnalise : supporte des variables ${...} (Text4Shell)
    @PostMapping("/admin/coupons/preview")
    public Map<String, Object> coupon(@RequestParam String label) {
        StringSubstitutor interp = StringSubstitutor.createInterpolator();
        return Map.of("label", interp.replace(label));
    }

    // Synchronisation du panier depuis l'appli mobile (parse JSON fastjson + guava/collections)
    @PostMapping("/api/cart/sync")
    public Map<String, Object> cartSync(@RequestBody String body) {
        Object parsed = JSON.parse(body);                        // fastjson autotype
        List<String> items = new ArrayList<>();
        if (parsed instanceof Map) {
            for (Object k : ((Map<?, ?>) parsed).keySet()) items.add(String.valueOf(k));
        }
        boolean notEmpty = CollectionUtils.isNotEmpty(items);    // commons-collections
        String summary = Joiner.on(" | ").skipNulls().join(items); // guava
        return Map.of("synced", notEmpty, "items", summary);
    }

    // Tokenisation d'une carte de paiement (provider BouncyCastle)
    @PostMapping("/account/card/tokenize")
    public Map<String, Object> tokenize(@RequestParam String card) throws Exception {
        Cipher c = Cipher.getInstance("AES/ECB/PKCS5Padding", "BC");
        c.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec("1234567890123456".getBytes(StandardCharsets.UTF_8), "AES"));
        byte[] ct = c.doFinal(card.getBytes(StandardCharsets.UTF_8));
        return Map.of("token", Base64.getEncoder().encodeToString(ct));
    }

    // Mise a jour rapide d'un produit : liaison form -> bean (commons-beanutils, CVE-2019-10086)
    @PostMapping("/admin/product/quick-update")
    public Map<String, Object> quickUpdate(@RequestParam Map<String, String> params) throws Exception {
        com.vulnshop.model.Product p = new com.vulnshop.model.Product();
        BeanUtils.populate(p, params);                           // class.* accessible
        return Map.of("name", String.valueOf(p.getName()), "price", p.getPrice());
    }
}
