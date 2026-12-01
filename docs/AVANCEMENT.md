# VulnShop — Avancement du projet

**PFE : Plateforme Cloud-Native sécurisée** — analyse des dépendances (hack & fix),
DevSecOps, Data Security, détection d'anomalies par ML en Red/Blue Team.
Application support : **VulnShop**, e-commerce Spring Boot délibérément vulnérable (lab isolé).

Dernière mise à jour : 2026-11-30.

---

## 1. Principe directeur — « de vraies entrées »

Les failles ne vivent **pas** dans des endpoints de démo `/vuln`. Chaque faille (OWASP
et dépendance) est atteignable par une **fonctionnalité réelle** de la boutique
(recherche, avis, achat, inscription, profil, contact, admin…), exactement comme une
vraie appli compromise (modèle Juice Shop / DVWA).

> Les paires historiques `/vuln` + `/fix` sont **conservées comme référence
> « hack vs fix »** pour le mémoire (comparaison code vulnérable / code corrigé),
> mais l'usage réel de l'appli passe par les vraies routes ci-dessous.

---

## 2. Stack technique

| Élément | Choix |
|---|---|
| Framework | Spring Boot 2.7.5, Java 17 (`javax.*`) |
| Vue | Thymeleaf (fragments navbar/sidebar/footer + carousels) |
| Accès données | `JdbcTemplate` + `RowMapper` (concaténation SQL volontaire) |
| BDD | H2 fichier (persistant) par défaut ; profil MySQL (docker-compose, 3307) |
| Seed | `DataInitializer` : 16 produits, 3 comptes + profils, avis, commandes, messages |
| Comptes | `admin/admin123` (ADMIN), `zineb/password1`, `maha/qwerty` (USER) |
| Comptes clients | **Inscription ouverte** (`/register`) ; **connexion obligatoire pour commander** |
| Logging | Log4j2 2.14.1 (backend réel → Log4Shell exploitable) |

---

## 3. OWASP Top 10:2025 — couverture par de vraies fonctionnalités

| Axe 2025 | Vraie fonctionnalité | Faille | Statut |
|---|---|---|---|
| A01 Broken Access Control | `GET /receipt/{ref}` ; `GET /account/order/{id}` | IDOR — aucun contrôle de propriété | ✅ réel |
| A01 Privilege Escalation | `POST /register` (param `role`) | mass assignment → compte ADMIN | ✅ réel (nouveau) |
| A01 (SSRF) | `POST /admin/product/fetch-image` ; `POST /account/profile/check-avatar` | fetch d'URL serveur | ✅ réel |
| A02 Security Misconfiguration | `/actuator/*`, `/h2-console`, stacktraces | exposition / console ouverte | ✅ réel (config) |
| A03 Software Supply Chain | 20 dépendances (voir §4) | CVE connues réellement atteignables | ✅ réel |
| A04 Cryptographic Failures | `POST /account/card/tokenize` ; stockage mdp ; fiches clients | AES/ECB, secrets en dur, mdp/PII en clair | ✅ réel |
| A05 Injection — SQL | `GET /search` ; `POST /login` ; `GET /admin/customers?q=` | requête concaténée | ✅ réel |
| A05 Injection — XSS stocké | `POST /reviews` ; `POST /account/profile` (bio) ; `POST /contact` | rendu `th:utext` côté fiche/admin | ✅ réel |
| A05 Injection — commande | `POST /admin/supplier/ping` | `ping` concaténé dans un shell | ✅ réel |
| A06 Insecure Design | `POST /buy` (« acheter en 1 clic ») | prix envoyé par le client, non revérifié | ✅ réel |
| A07 Authentication Failures | `POST /login` | pas de verrouillage, SQLi, message | ✅ réel (partiel) |
| A08 Integrity / Deserialization | `POST /api/orders/xml/import` | désérialisation XStream (import commandes) | ✅ réel |
| A09 Logging & Alerting Failures | `GET /search` | `q` + `User-Agent` journalisés → Log4Shell | ✅ réel |
| A10 Mishandling Exceptions | erreurs applicatives | stacktraces renvoyées au client | ✅ réel (config) |

---

## 4. Dépendances vulnérables (20) — réellement exploitables via de vraies features

Inchangé — voir le tableau détaillé dans `docs/dependances-20-exploitables.md`
et le mode opératoire dans `docs/EXPLOITATION-guide.md` (§2).
**Bilan dépendances : 20/20 câblées à de vraies features** (+ SpEL en bonus).

---

## 5. Espace client & administration (vraies features porteuses des mêmes failles)

Nouvelles fonctionnalités réalistes d'un e-commerce, **chacune porteuse d'une faille déjà
présente dans le projet** (pas d'endpoint de test) :

| Fonctionnalité | Route | Faille réelle portée |
|---|---|---|
| Inscription client | `GET/POST /register` | A01/A06 escalade via `role` ; A05 SQLi (unicité) ; A04 mdp clair |
| Connexion obligatoire pour commander | `/checkout`, `/payment`, `/buy` | contrôle d'accès métier ; commande rattachée au `user_id` de session |
| Tableau de bord client | `GET /account` | — (vraie page compte) |
| Mes commandes | `GET /account/orders` | liste des commandes du compte |
| Détail commande | `GET /account/order/{id}` | **A01 IDOR** (lecture sans contrôle de propriété) |
| Mon profil | `GET/POST /account/profile` | **A05 XSS stocké** (bio `th:utext` côté admin) |
| Vérifier l'avatar | `POST /account/profile/check-avatar` | **A01 SSRF** |
| Contact / support | `GET/POST /contact` | **A05 XSS stocké** (affiché dans la boîte admin) |
| Admin — Clients (CRM) | `GET /admin/customers` | **A05 SQLi** (filtre `q`) + **A04** PII/mdp/token en clair |
| Admin — Fiche client | `GET /admin/customer/{id}` | A04 PII en clair + A05 XSS (bio) |
| Admin — Boîte support | `GET /admin/messages` | **A05 XSS stocké** (message `th:utext`) |

UI : refonte **navbar** (menu compte + bandeau promo défilant), **sidebar** enrichie
(sections Compte / Administration + mini-carousel promo), nouveaux templates.

Schéma : colonnes `users(display_name, phone, address, avatar_url, bio, created_at)` +
table `contact_messages`, ajoutées en `ALTER TABLE ... IF NOT EXISTS` (BDD persistante).
Seed de commandes rattachées à des `user_id` distincts (démo IDOR) + messages de support.

---

## 6. DevSecOps / SCA — hack & fix

- **SCA** : OWASP Dependency-Check intégré au `pom.xml` (`mvn verify` ; `mvn -Pfixed verify`).
- **Profil `fixed`** : versions patchées. Exception : `commons-jxpath` (à retirer).
- À intégrer en CI : pipeline GitLab/GitHub Actions avec étape SCA bloquante + secret-scanning.

---

## 7. Data Security

- Secrets en dur dans `application.yml` (clé AES, secret JWT, mot de passe BD vide).
- Mots de passe + **PII clients** stockés en clair, exposés dans l'espace admin.
- AES/ECB (mode non sûr) via `POST /account/card/tokenize`.
- Paiement **simulé** : aucune donnée de carte réelle stockée.

---

## 8. Détection d'anomalies par ML (Red / Blue Team)

- Pipeline d'anomalies sur logs (Isolation Forest, contamination 0.03, F1 ≈ 0.75).
- Entrée : logs d'accès (les scénarios Red de `docs/EXPLOITATION-guide.md` §3 génèrent le
  trafic malveillant à détecter côté Blue : UNION SQL, `<script>` stockés, accès IDOR
  cross-utilisateur, `${jndi:`…).
- À compléter : features d'enrichissement + corrélation avec les endpoints sensibles.

---

## 9. Mini-projet parallèle — Log4Shell (CVE-2021-44228)

- Backend Log4j2 2.14.1 → lookup JNDI réellement déclenché par `GET /search`.
- Écouteur Python passif `log4shell-listener.py` (port 1389) : preuve de criticité, pas d'arme.

---

## 10. Lancer & tester

```bash
mvn spring-boot:run                 # http://localhost:8080
mvn verify                          # SCA (rapport des 20 CVE)
mvn -Pfixed spring-boot:run         # version corrigée (démo du fix)
```

Mode opératoire complet d'exploitation (OWASP + dépendances + nouvelles features) :
**`docs/EXPLOITATION-guide.md`**.

---

## 11. Reste à faire

- [ ] A07 complet : énumération d'utilisateurs + absence de rate-limiting sur le vrai `/login`.
- [ ] Durcir le `/register` côté FIX (rôle forcé serveur) et documenter l'avant/après.
- [ ] Pipeline CI DevSecOps (SCA + SAST + secret-scanning) bloquant.
- [ ] Enrichir le pipeline ML et le brancher sur les logs live.
- [ ] Durcir la version `fixed` (remplacer commons-jxpath, sans équivalent corrigé).

---

## 12. Journal des changements récents

- 2026-11-30 : **espace client complet** — inscription (`/register`, escalade de privilèges
  via `role`), **connexion obligatoire pour commander**, tableau de bord `/account`,
  « Mes commandes » + **détail commande IDOR** (`/account/order/{id}`), **profil** avec
  **bio XSS stocké** et **avatar SSRF**, **contact** (`/contact`) avec **XSS stocké** côté
  support admin.
- 2026-11-30 : **espace admin clients** — `/admin/customers` (recherche **SQLi** + PII/mdp/
  token **en clair**), `/admin/customer/{id}` (fiche + bio XSS), `/admin/messages` (boîte
  support XSS). Dashboard admin : compteur clients + accès rapides.
- 2026-11-30 : **refonte UI** navbar (menu compte + bandeau promo carousel) et sidebar
  (sections Compte/Admin + mini-carousel promo), nouveaux styles CSS.
- 2026-11-30 : schéma — colonnes profil `users` + table `contact_messages` (ALTER idempotent),
  seed de commandes multi-utilisateurs (démo IDOR) + messages support.
- 2026-11-30 : correctif build — `LoginController` (point-virgule dans le commentaire) ;
  guide d'exploitation `docs/EXPLOITATION-guide.md`.
- 2026-11-30 : 7 dépendances vulnérables ajoutées → **20 dépendances exploitables** (+ SpEL).
