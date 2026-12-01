# Guide de test des vulnérabilités — VulnShop

Base : http://localhost:8080 — lab isolé uniquement.
En PowerShell, utiliser `curl.exe` (pas `curl`). Les liens GET s'ouvrent au navigateur.

## 1. Dépendances vulnérables (13)

| # | Dépendance | Version | CVE | Sévérité | Utilisée par (endpoint réel) |
|---|---|---|---|---|---|
| 1 | log4j-core | 2.14.1 | CVE-2021-44228 (Log4Shell) | 10.0 | GET /api/lib/log?msg= |
| 2 | commons-text | 1.9 | CVE-2022-42889 (Text4Shell) | 9.8 | GET /api/lib/template?tpl= |
| 3 | snakeyaml | 1.30 | CVE-2022-1471 | 9.8 | lecture application.yml (Spring) |
| 4 | xstream | 1.4.5 | CVE-2013-7285 | 9.8 | /api/orders/xml/export, /import |
| 5 | commons-collections | 3.2.1 | CVE-2015-7501 | 9.8 | GET /api/lib/tags?csv= |
| 6 | commons-fileupload | 1.3.1 | CVE-2016-1000031 | 9.8 | POST /admin/product/upload |
| 7 | jackson-databind | 2.13.2 | CVE-2022-42003/42004 | 7.5 | JSON de toutes les API |
| 8 | mysql-connector-java | 8.0.11 | CVE-2019-2692 | 6.5 | pilote JDBC (profil mysql) |
| 9 | bcprov-jdk15on | 1.64 | CVE-2020-15522 | 5.9 | GET /api/lib/bc-encrypt?text= |
| 10 | fastjson | 1.2.24 | CVE-2017-18349 | 9.8 | POST /api/lib/json |
| 11 | guava | 24.1.1-jre | CVE-2018-10237 | 7.5 | GET /api/lib/tags?csv= |
| 12 | commons-beanutils | 1.9.3 | CVE-2019-10086 | 7.3 | POST /api/lib/bind |
| 13 | dom4j | 2.1.1 | CVE-2020-10683 | 9.8 | POST /api/orders/xml/parse |

### Tester la DÉTECTION (SCA) — la méthode qui fait foi
```
mvn verify
```
Rapport : target/dependency-check-report.html (échoue si CVSS >= 7, c'est normal avant correction).
Rapport sans échec : mvn org.owasp:dependency-check-maven:check "-DfailBuildOnCVSS=11"
Correction : mvn -Pfixed verify  (puis re-scan -> 0 HIGH/CRITICAL visé)

### Tester la REACHABILITÉ (la lib est bien sur le chemin d'exécution)
- log4j :        http://localhost:8080/api/lib/log?msg=test   (loggue via Log4j2 2.14.1)
- commons-text : http://localhost:8080/api/lib/template?tpl=${sys:java.version}   (interpolation -> prouve Text4Shell)
- xstream :      http://localhost:8080/api/orders/xml/export   (produit du XML via XStream)
- commons-collections + guava : http://localhost:8080/api/lib/tags?csv=a,b,c
- bouncycastle : http://localhost:8080/api/lib/bc-encrypt?text=hello
- fastjson :     curl.exe -X POST http://localhost:8080/api/lib/json -H "Content-Type: application/json" -d "{\"a\":1}"
- commons-beanutils : curl.exe -X POST "http://localhost:8080/api/lib/bind?name=Test&price=99"
- commons-fileupload : page /admin/product/upload/1 (bouton 📤 dans l'admin) -> téléverser une image
- dom4j (XXE) :  POST /api/orders/xml/parse d'un XML simple

> Démonstration de la DÉTECTION = SCA (mvn verify). La REACHABILITÉ prouve que la lib est utilisée.
> L'exploitation RCE complète (Log4Shell/fastjson/xstream) nécessite un listener contrôlé en lab
> et n'est pas couverte ici.

## 2. Failles OWASP Top 10:2025

| Catégorie | Faille | Test |
|---|---|---|
| A01 Broken Access Control | IDOR | GET /api/orders/vuln/1 |
| A01 | Fonction admin | GET /api/admin/vuln/users (users + mots de passe) |
| A01 | SSRF | GET /api/product-image/fetch/vuln?url=http://localhost:8080/actuator |
| A01 | CSRF | curl.exe -X POST "http://localhost:8080/api/account/email/vuln?userId=2&email=x@evil.com" |
| A02 Misconfiguration | Actuator/H2/stacktrace | /actuator/env , /h2-console , /api/debug/vuln |
| A03 Supply Chain | dépendances vulnérables | mvn verify (voir section 1) |
| A04 Cryptographic | stockage mdp MD5 | curl.exe -X POST "http://localhost:8080/api/crypto/store/vuln?password=test" |
| A04 | AES/ECB clé en dur | /api/crypto/encrypt/vuln vs /encrypt/fix |
| A04 | timing | /api/crypto/verify-token/vuln |
| A05 Injection | SQLi | http://localhost:8080/api/products/search/vuln?name=' OR '1'='1 |
| A05 | XSS stocké | avis produit avec <script>alert('XSS')</script> |
| A05 | XSS réfléchi | /search/reflected/vuln?q=<script>alert(1)</script> |
| A05 | Command Injection | /api/admin/ping/vuln?host=127.0.0.1;id (Linux/Docker) |
| A05 | Path Traversal | /api/invoices/vuln?file=../../../../etc/passwd (Linux) |
| A06 Insecure Design | prix client | curl.exe -X POST http://localhost:8080/checkout/vuln -d "productId=1&price=1&quantity=1" |
| A06 | filtrage client | /api/catalog/vuln (expose coût/marge) |
| A07 Auth Failures | énumération/token | curl.exe -X POST "http://localhost:8080/api/login/vuln?username=admin&password=faux" |
| A08 Data Integrity | désérialisation | /api/orders/export/1 puis POST /api/orders/import/vuln |
| A09 Logging | log injection | curl.exe -X POST "http://localhost:8080/api/log/vuln" -d "message=x%0AFAKE LOG" |
| A10 Mishandling | fail-open | /api/process/vuln?amount=abc (allowed:true + détail exception) |

Chaque faille a sa version corrigée en /fix (ou profil prod / fixed).
