# Avancement — Plateforme Cloud-Native sécurisée

**Projet :** Analyse des dépendances (hack & fix), DevSecOps, Data Security et détection d'anomalies par ML en Red/Blue Team
**Application cible :** VulnShop — e-commerce Spring Boot volontairement vulnérable (lab isolé)
**Dernière mise à jour :** 2026-12-01

---

## 1. Où on en est (synthèse)

Le socle (lab + application) est en place. Le **cœur du projet — Phase 2, analyse des dépendances — est quasi bouclé** (deux SCA, Dependency-Check + Trivy, qui se cross-valident). On avance dans la **Phase 3 (DevSecOps : SCA + SAST exécutés ; DAST + pipeline CI à faire)**. Les phases 4 à 8 restent à démarrer.

| Phase | Pilier | État | Reste à faire |
|---|---|---|---|
| 0 — Lab & prérequis | Socle | ✅ 90 % | Threat model STRIDE ; arborescence complète (k8s/, ml-anomaly/…) |
| 1 — App vulnérable | Cible | ✅ Fait | — (VulnShop complet, OWASP Top 10:2025) |
| 2 — Analyse des dépendances (hack & fix) | **Cœur** | 🔄 ~90 % | SBOM CycloneDX (génération), preuves hack, FIX avant/après chiffré |
| 3 — Pipeline DevSecOps | DevSecOps | 🔄 ~45 % | Lancer DAST (ZAP) ; écrire `devsecops.yml` (CI bloquante) |
| 4 — K8s durci (cloud-native) | Cloud-Native | ⬜ À faire | k3d/kind, securityContext, NetworkPolicy, Kyverno, WAF |
| 5 — Data Security | Data Security | ⬜ À faire | Gitleaks, Vault/Sealed Secrets, TLS, hardening BD, masquage PII |
| 6 — Détection ML (Blue) | ML | ⬜ À faire | Collecte logs, SIEM, Isolation Forest (scénarios Red déjà écrits) |
| 7 — Red/Blue/Purple | Red/Blue | 🔄 Red documenté | Blue (détection) + Purple (boucle), dépendent du SIEM+ML |
| 8 — Métriques & rapport | Livrable | ⬜ À faire | Avant/après CVE, MTTD/MTTR, F1 ML, mémoire |

---

## 2. Ce qui a été fait (détail par pilier)

### Phase 0-1 — Socle & application
- **Lab isolé** : app jouée en local (`localhost:8080`), jamais exposée.
- **VulnShop** : e-commerce Spring Boot 2.7.5 sur mesure, **failles applicatives + 20 dépendances vulnérables**, structurée par **OWASP Top 10:2025** (un contrôleur par risque, `/vuln` + `/fix` en référence).
- **Dockerfile** + `docker-compose.yml`. **Git** : baseline (tag `vulnerable-baseline`) + publication GitHub, attribution « claude » retirée.

### Phase 2 — Analyse des dépendances (hack & fix) — cœur du projet
- **Inventaire CVE** (`reports/cve-inventory.md`) : 20 dépendances + SpEL + commons-io transitive.
- **Dependency-Check** (SCA n°1, pom 13.0.0, `failBuildOnCVSS 11`, clé NVD) — **scan exécuté** 2026-12-01 : **26 deps signalées, 24 HIGH/CRITICAL**, CVSS réels.
- **Trivy** (SCA n°2) sur l'**image Docker** : **210 vulns** = **13** (base Alpine : openssl, busybox, libexpat) + **197** (fat-jar : **27 CRITICAL, 89 HIGH**). → Cross-valide Dependency-Check + ajoute la **couche OS**.
- **SBOM CycloneDX** : plugin **2.9.3** ajouté au `pom.xml` — *génération à lancer*.
- **Matrice de priorisation** : CVSS + EPSS + CISA KEV + Reachability + Exposure.

### Phase 3 — DevSecOps (en cours)
- **Cartographie OWASP Top 10:2025 ↔ VulnShop** : A01–A10, endpoint réel, payload, détection, correctif, 5 scénarios Red→Blue.
- **SAST — SonarQube exécuté** (plugin `sonar-maven-plugin` 5.8.0.7211) : **18 issues** (17 vulnérabilités + 1 code smell), dette ~6h20 :
  - **1 BLOCKER** : mot de passe en dur (`ExtraVulnController:56`).
  - **4 CRITICAL** : AES/ECB (`CryptoController:53`, `ExtraVulnController:54`), MD5 (`CryptoHelper:20`), propriétés JavaBean non sûres / mass-assignment (`ExtraVulnController:65`).
  - **11 MAJOR** : dont **9 SQLi** par concaténation (détectées en *taint-analysis* avec flux de données) dans `SqlInjectionController` (×3), `LoginController`, `ShopController`, `AdminController`, `AccountController`, `DataInitializer` (×2) ; + taille d'upload (`UploadConfig`), ReDoS regex (`SupplyChainVulnController`).
  - **2 MINOR** : variable PATH exécutables (`AdminController`, `CommandInjectionController`).
  - Mapping : **A05** (injection SQL + commande), **A04** (crypto AES/ECB, MD5, secret en dur), **A08/A01** (mass-assignment).
- **SCA** opérationnel (Dependency-Check + Trivy). **DAST (ZAP)** : *à exécuter*.

---

## 3. Décisions & constats clés (à défendre au jury)

- **OWASP Top 10:2025** (pas 2021) : SSRF → A01 ; **A03 Software Supply Chain Failures** (nouveau #3, = SCA) ; **A10 Mishandling of Exceptional Conditions** (nouveau).
- **Log4Shell** : CVSS **10.0**, **seule CVE du projet dans la CISA KEV**, EPSS **97,6 %** — démo n°1.
- **L'EPSS seul trompe** ; **Reachability décisive** (fastjson `provided` → Faible) ; **commons-jxpath** sans correctif → retrait.
- **Complémentarité prouvée sur le terrain** :
  - **SCA** (Dependency-Check + Trivy) trouve les **CVE des libs** mais **aucune faille de ton code**.
  - **SAST** (SonarQube) trouve les **failles de code** (9 SQLi, AES/ECB, MD5, secret en dur, mass-assignment) mais **aucune CVE de dépendance**.
  - → Les deux familles sont **disjointes** : il faut les deux (+ DAST). C'est l'argument central du mémoire.
- **Rôle des outils** : SAST (code : SonarQube, Semgrep) · SCA (dépendances : Dependency-Check, Trivy) · DAST (app en marche : OWASP ZAP).

## 4. Notes techniques
- **JDK 21/25** : libs ère Java 8 (MVEL, XStream) → `--add-opens`.
- **Dependency-Check** : clé NVD requise ; seuil CVSS≥7 en `...:check` fait échouer le build (attendu).
- **SonarScanner** : plugin dans le `pom.xml` (préfixe `sonar`) ; auth par token (variable d'env, jamais en clair) ; compiler avant l'analyse ; clé projet `com.vulnshop:vulnshop`.
- **Trivy** : `--scanners vuln --timeout 15m` ; scanner un dossier (`target\`), pas un seul `.jar` ; Java DB en cache 3 jours.

## 5. Livrables produits (dossier `reports/`)
- `cve-inventory.md` + `inventaire-dependances-CVSS-reels.docx` — inventaire CVE
- `priorisation.md` + `matrice-priorisation.docx` — matrice de priorisation
- `owasp-top10-2025.md` + `owasp-top10-2025-cartographie.docx` — cartographie OWASP 2025
- `trivy-image.txt` — scan Trivy image (210 vulns)
- `sonar-issues.json` — export SAST SonarQube (18 issues)
- `SCA-setup.md`, `dependency-tree.txt`, `resolved-dependencies.txt`, `effective-pom.xml`
- Rapports de scan : `target/dependency-check-report.{html,json,sarif}`, `target/sonar/`
- `docs/` : `vulnerabilities.md`, `EXPLOITATION-guide.md`, `dependency-analysis.md`, guides de tests

---

## 6. Prochaines étapes immédiates

**Clôturer le cœur (Phases 2 → 3) :**
1. **SBOM** : `mvn org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeAggregateBom`.
2. **DAST (ZAP)** contre l'app en marche → rapport applicatif.
3. **FIX avant/après chiffré** : `mvn -Pfixed verify` → « X CVE HIGH/CRITICAL → 0 » (+ ré-analyse SonarQube `-Pfixed` → les 17 vulnérabilités de code doivent chuter).
4. **Pipeline CI** `.github/workflows/devsecops.yml` qui **fait échouer** un build vulnérable (SAST + SCA + secrets + scan image + DAST).

**À planifier ensuite :** threat model STRIDE · K8s durci (Phase 4) · Data Security (Phase 5) · SIEM + ML Isolation Forest (Phase 6) · Red/Blue/Purple + métriques (Phases 7-8).
