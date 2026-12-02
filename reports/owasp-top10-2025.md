# Cartographie OWASP Top 10:2025 ↔ VulnShop (hack & fix)

> Couche **applicative** (SAST/DAST), complémentaire de l'analyse des dépendances (SCA).
> Chaque faille est atteinte par une **vraie fonctionnalité** de la boutique ; les paires
> `/vuln` + `/fix` restent en référence code. **Lab isolé uniquement**, preuves bénignes.
> Base : `http://localhost:8080`.

## Changements 2021 → 2025 qui structurent le projet

| 2025 | Catégorie | Évolution depuis 2021 |
|---|---|---|
| A01 | Broken Access Control | #1 inchangé — **absorbe le SSRF** (ex-A10:2021) |
| A02 | Security Misconfiguration | monte de A05 → **A02** |
| A03 | **Software Supply Chain Failures** | **NOUVEAU** #3 — élargit « Composants vulnérables » (ex-A06) ← *pilier SCA du sujet* |
| A04 | Cryptographic Failures | descend de A02 → A04 |
| A05 | Injection | descend de A03 → A05 |
| A06 | Insecure Design | descend de A04 → A06 |
| A07 | Authentication Failures | inchangé |
| A08 | Software or Data Integrity Failures | inchangé |
| A09 | Security Logging & Alerting Failures | renommé (ex-Logging & Monitoring) |
| A10 | **Mishandling of Exceptional Conditions** | **NOUVELLE** catégorie |

## Cartographie détaillée (entrée réelle · payload · détection · correctif)

### A01 — Broken Access Control *(inclut le SSRF)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| IDOR commandes | `GET /account/order/{id}`, `/receipt/{ref}` | `/account/order/3` (commande d'un autre client) | DAST | `order.user_id == session` (ou ADMIN) |
| Escalade privilège (mass assignment) | `POST /register` | `role=ADMIN` forgé dans le form | DAST / revue | Forcer `role=USER` côté serveur |
| Fonction admin exposée | `GET /api/admin/vuln/users` | appel direct, aucun contrôle | DAST | Contrôle de rôle ADMIN |
| SSRF import image | `POST /admin/product/fetch-image` | `url=http://127.0.0.1:8080/actuator/env` | DAST | Allow-list domaines, blocage IP privées |
| SSRF vérif. avatar (métadonnées cloud) | `POST /account/profile/check-avatar` | `url=http://169.254.169.254/latest/meta-data/` | DAST | idem + pas de redirection interne |

### A02 — Security Misconfiguration *(ex-A05)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Actuator / console H2 / stacktraces exposés | `application.yml` (défaut), `/h2-console` | `/actuator/env`, console H2 ouverte (`sa`/vide) | scan config / DAST | Profil `prod`, exposition minimale |
| Divulgation d'info (debug) | `GET /api/debug/vuln` | appel direct | DAST | Retirer l'endpoint en prod |

### A03 — Software Supply Chain Failures *(NOUVEAU #3 — pilier SCA)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| 20 dépendances vulnérables (Log4Shell, Text4Shell, SnakeYAML, XStream…) | `pom.xml` → vraies features | `GET /search?q=${jndi:ldap://127.0.0.1:1389/x}` | **SCA** (Dependency-Check, Trivy, SBOM) | Profil `fixed` / montée de version |

→ Détail : `reports/cve-inventory.md`, `reports/priorisation.md`, rapport Dependency-Check.

### A04 — Cryptographic Failures *(ex-A02)*
| Vulnérabilité | Entrée réelle | Payload / preuve | Détection | Correctif |
|---|---|---|---|---|
| Mots de passe MD5 / en clair | `POST /api/crypto/store/vuln` ; fiches clients admin | `password` affiché en clair dans `/admin/customers` | SAST | BCrypt (salé, lent) |
| AES/ECB + clé en dur | `POST /account/card/tokenize` ; `/api/crypto/encrypt/vuln` | 2 blocs identiques → même chiffré (motif ECB) | SAST | AES/GCM + IV aléatoire + Vault |
| Secrets en dur | `application.yml` (`aes-key`, `jwt.secret`) | secret-scanning (Gitleaks) | SAST / secret-scan | Secrets en coffre |

### A05 — Injection *(ex-A03)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| SQLi recherche produit | `GET /search?q=` | `q=a' OR '1'='1` | SAST / DAST | Requête paramétrée |
| SQLi login | `POST /login` | `username=admin' -- ` | SAST / DAST | Paramétrage |
| SQLi clients admin (UNION) | `GET /admin/customers?q=` | `q=zzz' UNION SELECT … FROM users -- ` | SAST / DAST | Paramétrage |
| XSS stocké — avis | `POST /reviews` | `content=<script>alert('xss')</script>` | DAST | `th:text` + encodage sortie |
| XSS stocké — profil (bio) → admin | `POST /account/profile` | `bio=<script>…</script>` exécuté dans `/admin/customer/{id}` | DAST | Encodage sortie |
| XSS stocké — contact → support | `POST /contact` | `message=<img src=x onerror=alert()>` | DAST | Encodage sortie |
| Injection de commande | `POST /admin/supplier/ping` | `host=127.0.0.1; id` | SAST / DAST | ProcessBuilder sans shell + allow-list |
| Traversée de répertoires | `GET /api/invoices/vuln?file=` | `file=../../…` | DAST | Chemin canonique sous racine |

### A06 — Insecure Design *(ex-A04)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Prix piloté par le client | `POST /buy` | `price=1` (PC à 1 MAD) | DAST / revue | Recalcul serveur du prix |
| Filtrage côté client (fuite marge) | `GET /api/catalog/vuln` | champs coût/marge renvoyés au client | revue | Ne renvoyer que les champs publics |

### A07 — Authentication Failures *(inchangé)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Énumération + pas d'anti-bruteforce + token prédictible | `POST /login`, `/api/login/vuln` | messages distincts ; bruteforce sans verrouillage | DAST | Message générique, verrouillage, token aléatoire |

### A08 — Software or Data Integrity Failures *(inchangé)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Désérialisation XML (XStream) | `POST /api/orders/xml/import` | `@order.xml` → `fromXML` | SAST / SCA | Allow-list de types XStream |
| XXE (dom4j) | `POST /api/orders/xml/parse` | XML avec entité externe | DAST / SAST | Parseur sans entités externes |
| Désérialisation Java native | `POST /api/orders/import/vuln` | objet sérialisé (gadget ysoserial) | SAST / SCA | Éviter la deser native / allow-list |

### A09 — Security Logging & Alerting Failures *(renommé)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Log injection + Log4Shell | `/search` (`q` + User-Agent via Log4j2 2.14.1) | `q=${jndi:ldap://127.0.0.1:1389/x}` ; CR/LF → fausses entrées | SAST / SCA | Log paramétré, Log4j ≥ 2.17, pas de JNDI |
| Logs insuffisants | `POST /api/log/vuln` | saut de ligne → forge d'entrées | SAST | Neutraliser CR/LF, logs structurés |

### A10 — Mishandling of Exceptional Conditions *(NOUVEAU)*
| Vulnérabilité | Entrée réelle | Payload | Détection | Correctif |
|---|---|---|---|---|
| Fail-open + fuite de détail d'exception | `GET /api/process/vuln?amount=` ; `include-stacktrace=always` | `amount` invalide → stacktrace renvoyée + traitement « fail-open » | revue / DAST | Fail-closed + message générique + log serveur |

## Priorisation — scénarios à démontrer (Red → Blue)

Chaîne d'attaque réaliste combinant plusieurs catégories, à rejouer en priorité :

1. **Prise de contrôle par inscription** (A01 + A05) — `register role=ADMIN` → `/admin/customers` → SQLi `UNION` → **dump de toute la base clients (mdp en clair)**. *Blue* : pic de comptes ADMIN, `UNION SELECT` dans les logs, lecture massive de `users`.
2. **XSS stocké → compromission admin** (A05) — `/contact` ou `/account/profile` (bio) → script exécuté dans `/admin/messages` / `/admin/customer/{id}` → **vol de session admin**. *Blue* : `<script>`/`onerror` dans les champs stockés.
3. **IDOR commandes** (A01) — énumération `/account/order/{id}` → **fuite des commandes d'autrui**. *Blue* : accès cross-utilisateur à des id non possédés.
4. **Fraude au prix** (A06) — `/buy price=1` → **commande sous-évaluée**. *Blue* : écart prix payé / prix catalogue.
5. **Log4Shell** (A03 + A09) — `/search?q=${jndi:...}` → **callback JNDI** (listener passif). *Blue* : chaîne `${jndi:` + connexion sortante `:1389`.

Chaque scénario alimente le trafic malveillant à détecter par le pipeline **ML (Isolation Forest)** et le SIEM : entropie des chemins, pics d'erreurs, méthodes rares, UA inconnus, accès cross-utilisateur.

## Détection par couche (ce qui attrape quoi)

- **SAST** (Semgrep, FindSecBugs) : SQLi, XSS, crypto faible, command injection, log injection, deser — *analyse du code source*.
- **DAST** (OWASP ZAP) : IDOR, SSRF, XSS réfléchi/stocké, auth, misconfig, traversal — *app en marche*.
- **SCA** (Dependency-Check, Trivy, SBOM) : A03 — *dépendances* (couverte par l'inventaire CVE).
- **Secret-scanning** (Gitleaks) : secrets en dur (A04).

> Après chaque `/fix` → re-test : la faille disparaît du rapport DAST/SAST, et la CVE du rapport SCA. Chiffrer l'avant/après.
