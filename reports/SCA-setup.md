# Faire tourner l'analyse SCA (détection des 20 CVE)

`mvn verify` a échoué **avant** l'analyse : OWASP Dependency-Check n'a pas pu télécharger la
base NVD (l'API NVD renvoie **403/404** sans clé → `NoDataException: No documents exist`).
Ce n'est donc **pas** le résultat de tes CVE — aucune analyse n'a eu lieu. Deux solutions.

## Option A — OWASP Dependency-Check avec clé API NVD (voie de ton plan)

1. Demande une **clé API NVD gratuite** (email instantané) :
   https://nvd.nist.gov/developers/request-an-api-key
2. Le `pom.xml` lit déjà la clé depuis la variable d'environnement `NVD_API_KEY`
   (`<nvdApiKey>${env.NVD_API_KEY}</nvdApiKey>`). Dans PowerShell :
   ```powershell
   $env:NVD_API_KEY = "COLLE-TA-CLE-ICI"
   mvn verify
   ```
3. **Premier run** : le téléchargement complet de la NVD prend ~10–30 min (normal, une seule
   fois ; ensuite mis en cache 7 jours via `nvdValidForHours`). Les runs suivants sont rapides.
4. Résultat attendu : le build **échoue volontairement** (`failBuildOnCVSS 7`) en **listant tes CVE**,
   et génère `target/dependency-check-report.html` (+ JSON + SARIF). C'est ÇA, le livrable.

> Important : définis bien `NVD_API_KEY` dans la MÊME fenêtre PowerShell avant `mvn verify`.
> Sans la variable, la clé reste vide et l'erreur 403/404 revient.

## Option B — Trivy (recommandé : rapide, pas de clé NVD)

Trivy télécharge sa propre base (pas l'API NVD) et scanne directement le JAR packagé.

1. Installer Trivy (tu as `scoop`) :
   ```powershell
   scoop install trivy
   ```
   (ou via Chocolatey : `choco install trivy`)
2. Scanner le projet / le JAR :
   ```powershell
   mvn clean package -DskipTests
   trivy fs --scanners vuln --severity CRITICAL,HIGH,MEDIUM target\vulnshop-1.0.0.jar
   ```
   ou le dossier complet (lit le pom + les JAR du target) :
   ```powershell
   trivy fs --scanners vuln .
   ```
3. Pour un rapport fichier :
   ```powershell
   trivy fs --scanners vuln --format table -o reports\trivy-report.txt target\vulnshop-1.0.0.jar
   ```

## Ensuite

Quelle que soit l'option, colle-moi la sortie (liste des CVE + CVSS) : je complète
`reports/cve-inventory.md` avec les **CVSS réels** et les éventuelles dépendances **transitives**
révélées, pour un inventaire exact au lieu d'indicatif.
