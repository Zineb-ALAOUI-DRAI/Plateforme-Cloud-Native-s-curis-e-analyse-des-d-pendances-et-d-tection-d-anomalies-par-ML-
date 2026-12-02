# VulnShop — E-commerce volontairement vulnérable (lab Hack & Fix)

Application Spring Boot support du projet **« Plateforme Cloud-Native sécurisée »**
(analyse des dépendances, DevSecOps, Data Security, détection d'anomalies ML, Red/Blue).
Elle couvre **l'OWASP Top 10:2025**, chacune en version
**/vuln** et **/fix**.

>  **LAB ISOLÉ UNIQUEMENT.** Vulnérabilités intentionnelles. Ne jamais exposer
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


## Cartographie des vulnérabilités
Toutes les failles, leurs endpoints, la détection et le correctif :
**`docs/vulnerabilities.md`**.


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
