# Analyse des dépendances (SCA) — Hack & Fix

Pilier central du sujet. VulnShop embarque des **dépendances réellement vulnérables**,
détectées par **OWASP Dependency-Check**. Chacune est réaliste pour une boutique en ligne.

## Lancer l'analyse

```bash
# Rapport complet (HTML/JSON/SARIF) + échec si CVSS >= 7
mvn verify
# ou cibler uniquement la SCA
mvn org.owasp:dependency-check-maven:check
# Rapport : target/dependency-check-report.html
```
Complément image/conteneur (DevSecOps) :
```bash
trivy fs --scanners vuln --severity HIGH,CRITICAL .
trivy image --severity HIGH,CRITICAL vulnshop:1.0.0
```

## Inventaire des dépendances vulnérables

| Dépendance | Version | CVE principale | CVSS | Impact | Où dans VulnShop | Correctif (profil `fixed`) |
|---|---|---|---|---|---|---|
| log4j-core | 2.14.1 | CVE-2021-44228 (Log4Shell) | 10.0 | RCE | classpath (inventaire SCA) | 2.23.1 |
| commons-text | 1.9 | CVE-2022-42889 (Text4Shell) | 9.8 | RCE | moteur de "templates" de description produit | 1.11.0 |
| snakeyaml | 1.30 | CVE-2022-1471 | 9.8 | RCE via parsing YAML | import de config/catalogue YAML | 2.2 |
| xstream | 1.4.5 | CVE-2013-7285 (+ deser) | 9.8 | RCE à la désérialisation | export/import XML de commandes (lié A08) | 1.4.20 |
| commons-collections | 3.2.1 | CVE-2015-7501 | 9.8 | RCE via gadget de désérialisation | présent (chaîne de gadgets classique) | 3.2.2 |
| commons-fileupload | 1.3.1 | CVE-2016-1000031 | 9.8 | RCE | upload d'images produit | 1.5 |
| jackson-databind | 2.13.2 | CVE-2022-42003 / 42004 | 7.5 | DoS / deser | (dé)sérialisation JSON de l'API | 2.15.4 |
| mysql-connector-java | 8.0.11 | CVE-2019-2692 | 6.5 | intégrité/accès | driver BD de production | 8.0.33 |
| bcprov-jdk15on | 1.64 | CVE-2020-15522 | 5.9 | timing/ECDSA | leçon crypto (A02) | 1.78 |
| spring-boot (parent) | 2.7.5 | plusieurs (spring-core, etc.) | var. | var. | socle | monter la ligne 2.7.x / 3.x |

> Les numéros exacts et le compte final sont donnés par **Dependency-Check** (le scanner
> fait foi). Reporte ici le résultat réel après le premier `mvn verify`.

## Méthode Hack & Fix (par dépendance)

1. **Détecter** — `mvn verify` → lire `dependency-check-report.html`, remplir le tableau.
2. **Prioriser** — CVSS + exploitabilité dans le contexte VulnShop.
3. **Prouver (lab)** — pour les CVE critiques et réellement atteignables via une
   fonctionnalité de l'app (ex. upload, import XML), démontrer l'impact **sur notre
   instance isolée**, capture dans `docs/preuves/`.
4. **Corriger** — `mvn -Pfixed verify` (remonte toutes les versions) ou montée ciblée.
5. **Re-scanner** — la CVE disparaît. Noter l'**avant/après** (HIGH/CRITICAL : X → 0).

## Avant / Après (indicateur clé du rapport)

| Sévérité | Avant (`mvn verify`) | Après (`mvn -Pfixed verify`) |
|---|---|---|
| CRITICAL | ___ | 0 (objectif) |
| HIGH | ___ | 0 (objectif) |
| MEDIUM | ___ | réduit |

## Automatisation (DevSecOps)
- **CI** : job Dependency-Check + Trivy bloquants (voir pipeline DevSecOps du dépôt `plateforme-secure`).
- **SBOM** : `syft dir:. -o cyclonedx-json` pour la traçabilité supply chain.
- **Veille continue** : activer Dependabot/Renovate pour les futures montées.

## Mise à jour — dépendances réellement câblées

Chaque dépendance vulnérable est désormais **utilisée par une vraie fonctionnalité** (plus seulement au classpath) :

| Dépendance | Utilisée par | Endpoint / usage réel |
|---|---|---|
| snakeyaml | Spring Boot | lecture de `application.yml` |
| jackson-databind | Spring MVC | JSON de toutes les API REST |
| mysql-connector-java | profil `mysql` | pilote JDBC |
| log4j-core | ExtraVulnController | `GET /api/lib/log?msg=` (Log4Shell) |
| commons-text | ExtraVulnController | `GET /api/lib/template?tpl=` (Text4Shell) |
| fastjson | ExtraVulnController | `POST /api/lib/json` (autotype) |
| bouncycastle | ExtraVulnController | `GET /api/lib/bc-encrypt?text=` |
| commons-collections + guava | ExtraVulnController | `GET /api/lib/tags?csv=` |
| commons-beanutils | ExtraVulnController | `POST /api/lib/bind` |
| commons-fileupload | UploadController | `POST /admin/product/upload` (upload image produit) |
| xstream | OrderXmlController | `GET /api/orders/xml/export`, `POST /api/orders/xml/import` |
| dom4j | OrderXmlController | `POST /api/orders/xml/parse` (XXE) |

Dépendances ajoutées : fastjson 1.2.24 (CVE-2017-18349), guava 24.1.1-jre (CVE-2018-10237),
commons-beanutils 1.9.3 (CVE-2019-10086), dom4j 2.1.1 (CVE-2020-10683 XXE).
