# VulnShop — Cartographie des vulnérabilités (OWASP Top 10:2025)

Projet aligné sur **OWASP Top 10:2025**. Chaque faille existe en **/vuln** (démonstration)
et **/fix** (remédiation). Lab isolé uniquement.

> Changements clés 2021 → 2025 qui impactent ce projet :
> - **SSRF** (A10:2021) est désormais dans **A01:2025 Broken Access Control**.
> - **Composants vulnérables** (A06:2021) devient **A03:2025 Software Supply Chain Failures** (monte au #3).
> - **Misconfiguration** passe #5 → **A02**. **Crypto** #2 → **A04**. **Injection** #3 → **A05**. **Insecure Design** #4 → **A06**.
> - Nouvelle catégorie **A10:2025 Mishandling of Exceptional Conditions**.

---

### A01:2025 — Broken Access Control *(inclut désormais le SSRF)*
| Faille | Endpoint VULN | Endpoint FIX | Détection | Correctif |
|---|---|---|---|---|
| IDOR commande | `GET /api/orders/vuln/{id}` | `/orders/fix/{id}` (`X-User-Id`) | DAST, revue | Vérif. propriété/rôle |
| Accès fonction admin | `GET /api/admin/vuln/users` | `/admin/fix/users` | DAST | Contrôle de rôle ADMIN |
| CSRF (changement e-mail) | `POST /api/account/email/vuln` | `/email/fix` (+`/csrf-token`) | DAST | Jeton anti-CSRF |
| **SSRF** (import image URL) | `GET /api/product-image/fetch/vuln?url=` | `/fetch/fix` | DAST | Schéma imposé + blocage IP internes |

### A02:2025 — Security Misconfiguration *(était A05:2021)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Actuator exposé, console H2, stack traces | `application.yml` (défaut) | profil `prod` | scan config, DAST | Exposition minimale |
| Divulgation d'info (debug) | `GET /api/debug/vuln` | `/debug/fix` | DAST | Retirer l'endpoint en prod |

### A03:2025 — Software Supply Chain Failures *(ex-« Composants vulnérables », NOUVEAU #3)*
**Pilier central du sujet.** Dépendances vulnérables embarquées, détectées par **OWASP Dependency-Check**.
| Élément | Où | Détection | Correctif |
|---|---|---|---|
| Log4Shell, Text4Shell, SnakeYAML, XStream, commons-*, Jackson, MySQL, BouncyCastle | `pom.xml` | `mvn verify` (Dependency-Check), Trivy, SBOM (Syft) | Profil `fixed` / montée de version |

→ Inventaire CVE complet + workflow dans **`docs/dependency-analysis.md`**.

### A04:2025 — Cryptographic Failures *(était A02:2021)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Stockage mdp | `POST /api/crypto/store/vuln` (MD5) | `/store/fix` (BCrypt) | SAST | Hash salé lent |
| Chiffrement | `/api/crypto/encrypt/vuln` (AES/ECB, clé en dur) | `/encrypt/fix` (AES/GCM) | SAST | Mode authentifié + clé en Vault |
| Timing | `/api/crypto/verify-token/vuln` | `/verify-token/fix` | revue | Comparaison temps constant |

### A05:2025 — Injection *(était A03:2021)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| SQLi (intro) | `GET /api/products/search/vuln?name=` | `/search/fix` | SAST, DAST | Requête paramétrée |
| SQLi (avancée, ORDER BY) | `GET /api/products/sort/vuln?by=` | `/sort/fix` | SAST, DAST | Liste blanche de colonnes |
| XSS réfléchi | `GET /search/reflected/vuln?q=` | `/search/reflected/fix` | DAST | Échappement contextuel |
| XSS stocké | `POST /reviews/vuln` | `/reviews/fix` | DAST | Échappement à l'affichage (`th:text`) |
| Injection de commande | `GET /api/admin/ping/vuln?host=` | `/ping/fix` | SAST, DAST | Pas de shell + validation |
| Traversée de répertoires | `GET /api/invoices/vuln?file=` | `/invoices/fix` | DAST | Chemin canonique sous la racine |

### A06:2025 — Insecure Design *(était A04:2021)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Confiance au prix client (HTML tampering) | `POST /checkout/vuln` | `/checkout/fix` | DAST, revue | Recalcul du prix côté serveur |
| Filtrage côté client (fuite coût/marge) | `GET /api/catalog/vuln` | `/api/catalog/fix` | revue | Ne renvoyer que les champs publics |

### A07:2025 — Authentication Failures *(inchangé)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Énumération, pas d'anti-bruteforce, token prédictible | `POST /api/login/vuln` | `/login/fix` | DAST | Message générique, verrouillage, token aléatoire |

### A08:2025 — Software or Data Integrity Failures *(inchangé)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Désérialisation Java native | `POST /api/orders/import/vuln` (+`/export/{id}`) | `/import/fix` (liste blanche) | SAST, SCA | Éviter la deser native / allowlist |

### A09:2025 — Security Logging & Alerting Failures *(inchangé)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Log injection / forging | `POST /api/log/vuln` | `/log/fix` | SAST | Neutraliser CR/LF, logs structurés |

### A10:2025 — Mishandling of Exceptional Conditions *(NOUVEAU)*
| Faille | VULN | FIX | Détection | Correctif |
|---|---|---|---|---|
| Fail-open + fuite de détail d'exception | `GET /api/process/vuln?amount=` | `/process/fix` | revue, DAST | Fail-closed + message générique + log serveur |

---

## Lien avec le projet (DevSecOps + Red/Blue + ML)
- Chaque `/vuln` rejoué = scénario **Red** → mappé MITRE ATT&CK.
- Les requêtes génèrent des **logs d'accès** → pipeline **ML** de détection d'anomalies (Blue).
- Le pipeline **DevSecOps** (SAST/SCA/DAST) bloque la réintroduction après `/fix`.
- **A03 (supply chain)** est le cœur « analyse des dépendances » : `mvn verify` → avant/après.
