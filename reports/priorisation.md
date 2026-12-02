# Matrice de priorisation des vulnérabilités — VulnShop

> Transforme les résultats SCA (OWASP Dependency-Check 13.0.0, scan 2026-12-01) et le SBOM CycloneDX
> en **plan d'exploitation / remédiation**. On **ne se base pas uniquement sur le CVSS** : on croise 5 critères.

## Méthode — 5 critères

| Critère | Ce qu'il mesure | Source |
|---|---|---|
| **CVSS** | Gravité technique (0–10) | NVD / Dependency-Check |
| **EPSS** | Probabilité d'exploitation à 30 jours (0–100 %) | FIRST EPSS (api.first.org) — **valeur datée, à réactualiser** |
| **CISA KEV** | Vulnérabilité **exploitée dans la nature** (catalogue officiel) | CISA KEV |
| **Reachability** | Le code vulnérable est-il **réellement atteignable** au runtime ? | Analyse du code + `resolved-dependencies.txt` |
| **Exposure** | La fonctionnalité est-elle **exposée** (public vs admin, auth requise) ? | Cartographie des endpoints VulnShop |

**Règle de composition utilisée :**
- Sink **non atteignable** (composant non packagé, ou code mort) → **Faible**, même si CVSS 9.8.
- Atteignable + (KEV **ou** EPSS élevé **ou** exploit public fiable) + CVSS ≥ 9 → **Critique**.
- Atteignable + CVSS 7–9 + exploit/gadget disponible → **Haute**.
- Atteignable mais **conditions** (serveur attaquant requis, auth admin, DoS seul) → **Moyenne**.
- Impact faible / utilitaire / **aucun correctif** → **Faible**.
- **Modificateur Exposure** : endpoint **public non authentifié** = +1 niveau de priorité.

## Constats clés (à défendre au jury)

1. **CVSS ≠ priorité.** `tomcat-embed-core` cumule ~70 CVE (9.8) mais c'est du socle framework, non épinglé ; la vraie cible de démo n°1 est **Log4Shell** (une seule CVE, mais KEV + EPSS 97,6 % + endpoint public).
2. **L'EPSS est inégal.** snakeyaml EPSS ~94 % vs commons-collections ~0,9 % — pourtant **les deux sont des RCE par gadget triviales**. L'EPSS reflète le *scanning Internet*, pas l'exploitabilité locale. Ne jamais déprioriser un gadget de désérialisation sur son seul EPSS.
3. **La CISA KEV est nécessaire mais insuffisante en lab.** Un seul de nos composants (Log4Shell) y figure ; snakeyaml, xstream, commons-collections, fastjson (pourtant exploités via Metasploit/Nuclei/botnet) n'y sont pas. En lab, **Reachability + Exposure** priment.
4. **Reachability décisive — l'exemple fastjson.** CVE-2017-18349 (9.8, exploité par le botnet Androxgh0st) est en scope **`provided`** → **absente du jar runtime** → **non exploitable dans VulnShop**. Priorité réelle : **Faible** (bien que remontée par la SCA sur le build).
5. **SCA vs SAST/DAST.** Les RCE « by design » (SpEL, OGNL, MVEL, Groovy) **n'ont pas de CVE** → invisibles pour la SCA ; priorisées via Reachability/Exposure et démontrées par **SAST/DAST**.

## Matrice de priorisation

EPSS : valeur réelle quand récupérée (datée 2026-12-01), sinon « n/d » (à tirer de FIRST EPSS, score journalier).

| Composant | CVE repr. | CVSS | EPSS | KEV | Reachability (endpoint) | Exposure | **Priorité** |
|---|---|---|---|---|---|---|---|
| log4j-core 2.14.1 | CVE-2021-44228 | 10.0 | **97,6 %** | **Oui** | Oui — `GET /search` (q, User-Agent) | **Public, sans auth** | **CRITIQUE** |
| commons-text 1.9 | CVE-2022-42889 | 9.8 | n/d (exploit public) | Non | Oui — `POST /admin/coupons/preview` | Admin | **CRITIQUE** |
| commons-collections 3.2.1 | CVE-2015-6420 | 9.8 | 0,9 % | Non | Oui — `POST /api/orders/import/vuln` (gadget ysoserial) | Authentifié | **HAUTE** |
| snakeyaml 1.30 | CVE-2022-1471 | 8.3 | **~94 %** | Non (PoC/Metasploit) | Oui — `POST /admin/settings/import` | Admin | **HAUTE** |
| xstream 1.4.5 | CVE-2021-21345 | 9.9 | ~33 % | Non (Nuclei) | Oui — `POST /api/orders/xml/import` | Authentifié | **HAUTE** |
| dom4j 2.1.1 | CVE-2020-10683 | 9.8 | n/d | Non | Oui — `POST /api/orders/xml/parse` (XXE) | Authentifié | **HAUTE** |
| velocity-engine-core 2.2 | CVE-2020-13936 | 8.8 | n/d | Non | Oui — `POST /admin/email/preview` (SSTI) | Admin | **HAUTE** |
| commons-beanutils 1.9.3 | CVE-2025-48734 | 8.8 | n/d | Non | Oui — `POST /admin/product/quick-update` | Admin | **HAUTE** |
| *RCE by design* : SpEL / OGNL / MVEL / groovy | — (pas de CVE) | n/a | n/a | Non | Oui — `/admin/reports/compute`, `GET /search?sortBy=` (OGNL **public**), `/admin/shipping/preview`, `/admin/promotions/preview` | OGNL **public**, autres Admin | **HAUTE** (via SAST/DAST) |
| mysql-connector-java 8.0.11 | CVE-2023-22102 | 8.3 | n/d | Non | Oui mais **serveur MySQL malveillant requis** — `POST /admin/datasource/test` | Admin | MOYENNE |
| jackson-databind 2.13.2 | CVE-2026-54512 | 8.1 | n/d | Non | Partiel — corps JSON API (conditions) | API | MOYENNE |
| h2 2.1.214 | CVE-2022-45868 | 7.8 | n/d | Non | Oui — console H2 ouverte `/h2-console` | Semi-public | MOYENNE |
| commons-compress 1.20 | CVE-2021-35515 | 7.5 | n/d | Non | Oui — `POST /admin/catalog/import-images` (Zip Slip) | Admin | MOYENNE |
| json-smart 2.3 | CVE-2023-1370 | 7.5 | n/d | Non | Oui — `POST /admin/catalog/import` (**DoS**) | Admin | MOYENNE |
| guava 24.1.1-jre | CVE-2023-2976 | 7.1 | n/d | Non | Oui — `POST /api/cart/sync` (temp-dir/**DoS**) | API | MOYENNE |
| bcprov-jdk15on 1.64 | CVE-2023-33202 | <7 | n/d | Non | Oui — `POST /account/card/tokenize` (crypto faible) | Authentifié | MOYENNE |
| commons-io 2.2 (transitive) | CVE-2021-29425 | ~5.3 | n/d | Non | Partiel — path traversal | Interne | FAIBLE |
| log4j-api 2.14.1 | CVE-2026-34479 | 6.9 | n/d | Non | Compagnon de log4j-core | — | FAIBLE |
| commons-lang3 3.12.0 | CVE-2025-48924 | <7 | n/d | Non | Utilitaire | Interne | FAIBLE |
| **fastjson 1.2.24** | CVE-2017-18349 | 9.8 | ~38 % | Non (VulnCheck KEV, botnet) | **NON — scope `provided`, absent du jar runtime** | — | **FAIBLE** (hors runtime) |
| commons-jxpath 1.3 | CVE-2022-40159/40160 | <7 (DC) | n/d | Non | Oui — `GET /search/advanced` (RCE CVE-2022-41852 non matchée par DC) | Public | FAIBLE* (à **retirer** : aucun correctif) |

\* Priorité « remédiation » spéciale : composant à retirer, pas à corriger (aucune version patchée publiée).

## Shortlist à démontrer (phase hack)

Sélection pour les preuves d'exploitation — forte valeur pédagogique, sink atteignable, exploit fiable :

1. **Log4Shell** (log4j-core) — `GET /search`, **public sans auth**, KEV, le cas emblématique → callback JNDI.
2. **Text4Shell** (commons-text) — `POST /admin/coupons/preview`, `${script:...}` → RCE.
3. **commons-collections / ysoserial** — `POST /api/orders/import/vuln` → illustre « EPSS bas, exploitation triviale ».
4. **snakeyaml** — `POST /admin/settings/import` → désérialisation YAML (EPSS ~94 %).
5. **xstream** — `POST /api/orders/xml/import` → désérialisation XML.
6. **dom4j XXE** — `POST /api/orders/xml/parse` → exfiltration de fichier.
7. **RCE by design (SpEL ou OGNL)** — `metric=7*7` / `sortBy=` → **49**, pour démontrer **SCA aveugle, SAST/DAST voit**.
8. **velocity SSTI** — `POST /admin/email/preview` → `#set($x=7*7)$x`.

Pour chaque démo : requête exacte, résultat observé, capture dans `docs/preuves/CVE-xxxx/`, puis disparition de la CVE après `mvn -Pfixed verify` (chiffré avant/après).

> **EPSS daté** : les valeurs ci-dessus sont celles du 2026-12-01. L'EPSS évolue chaque jour — pour la version finale du mémoire, retire les scores courants via FIRST EPSS (`api.first.org/data/v1/epss?cve=...`) et horodate-les.
