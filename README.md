# VulnShop — E-commerce volontairement vulnérable (lab Hack & Fix)

Application Spring Boot support du projet **« Plateforme Cloud-Native sécurisée »**
(analyse des dépendances, DevSecOps, Data Security, détection d'anomalies ML, Red/Blue).
Elle couvre **l'OWASP Top 10:2025**, chacune en version
**/vuln** et **/fix**.

> ⚠️ **LAB ISOLÉ UNIQUEMENT.** Vulnérabilités intentionnelles. Ne jamais exposer
> sur un réseau public. Lier à localhost.

## Démarrer

```bash
# Prérequis : Java 17, Maven
./mvnw spring-boot:run
# ou
mvn spring-boot:run
```
Boutique : http://localhost:8080/  ·  Console H2 (volontairement ouverte) : http://localhost:8080/h2-console

### Docker
```bash
docker build -t vulnshop:1.0.0 .
docker run --rm -p 127.0.0.1:8080:8080 vulnshop:1.0.0
```

## Analyse des dépendances (pilier central) — OWASP Dependency-Check

```bash
mvn verify                          # SCA : rapport + échec si CVSS >= 7
# rapport : target/dependency-check-report.html
mvn -Pfixed verify                  # phase FIX : versions corrigées (0 HIGH/CRITICAL visé)
```
Détail des CVE embarquées : `docs/dependency-analysis.md`.

## Comptes de démo
| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| admin | admin123 | ADMIN |
| zineb | password1 | USER |
| maha | qwerty | USER |

## Cartographie des vulnérabilités
Toutes les failles, leurs endpoints `/vuln` et `/fix`, la détection et le correctif :
**`docs/vulnerabilities.md`**.

Aperçu rapide :
- A01 Broken Access Control — `/api/orders/vuln/{id}`, `/api/admin/vuln/users`, `/api/account/email/vuln` (CSRF), `/api/product-image/fetch/vuln` (SSRF)
- A02 Security Misconfiguration — `application.yml`, `/api/debug/vuln`
- A03 Software Supply Chain — `pom.xml` (→ `mvn verify`)
- A04 Cryptographic Failures — `/api/crypto/{store,encrypt,verify-token}/vuln`
- A05 Injection — `/api/products/search/vuln`, `/sort/vuln`, `/search/reflected/vuln`, `/reviews/vuln`, `/api/admin/ping/vuln`, `/api/invoices/vuln`
- A06 Insecure Design — `/checkout/vuln`, `/api/catalog/vuln`
- A07 Authentication Failures — `/api/login/vuln`
- A08 Data Integrity Failures — `/api/orders/import/vuln` (+ `/export/{id}`)
- A09 Logging & Alerting — `/api/log/vuln`
- A10 Mishandling of Exceptional Conditions — `/api/process/vuln`

## Workflow Hack & Fix
1. **Identifier** : SAST (Semgrep/FindSecBugs), SCA (`mvn verify`), DAST (ZAP).
2. **Prouver** (lab) : rejouer l'endpoint `/vuln`, capturer la preuve.
3. **Corriger** : basculer sur la logique `/fix` / profil `fixed`.
4. **Vérifier** : re-scan → la faille disparaît ; la CI bloque la régression.

## Structure
```
vulnshop/
├── pom.xml                  # deps vulnérables (A06) + plugin Dependency-Check
├── Dockerfile
├── docs/
│   ├── vulnerabilities.md   # cartographie complète
│   └── dependency-analysis.md
└── src/main/
    ├── java/com/vulnshop/
    │   ├── controller/      # un contrôleur par famille de failles (vuln + fix)
    │   ├── model/ repository/
    └── resources/           # application.yml, schema.sql, data.sql, templates/
```

## Intégration au dépôt `plateforme-secure`
VulnShop est la **cible** ; le pipeline DevSecOps, les manifests K8s durcis, la Data
Security et le pipeline ML du dépôt `plateforme-secure` pointent dessus.
