# VulnShop — guide de validation des 20 dépendances depuis l'interface

> **Portée : laboratoire local uniquement.** Ce document aide à prouver qu'une
> dépendance est présente, atteignable et configurée de manière risquée. Il ne
> fournit pas de chaîne RCE, de gadget de désérialisation, de lecture de fichiers
> système, de commande système ni de chargement distant. Utiliser exclusivement
> `localhost`, les comptes de test et des données artificielles.

## 1. Résultat à produire pour chaque démonstration

Chaque scénario doit aboutir à un petit dossier de preuves :

1. Capture de l'écran de la fonctionnalité métier.
2. Requête HTTP sauvegardée dans Postman ou Burp.
3. Réponse HTTP, code de statut et heure du test.
4. Extrait de log applicatif ou paquet réseau si cela est pertinent.
5. Version Maven réellement résolue.
6. Conclusion : **présence**, **reachability**, **exploitabilité confirmée ou non**.

Une CVE dans un rapport SCA ne prouve pas à elle seule une exploitation. Le
scénario doit montrer que l'entrée utilisateur atteint effectivement la
bibliothèque concernée.

## 2. Démarrage et accès à l'interface

```powershell
mvn spring-boot:run
```

Ouvrir <http://localhost:8080>, puis se connecter avec le compte de laboratoire :

```text
Utilisateur : admin
Mot de passe : admin123
```

Les pages ajoutées dans l'interface sont :

| Fonction | Page | Routes métier appelées |
|---|---|---|
| Promotions | `/admin/promotions` | coupon, remise, livraison |
| Catalogue & imports | `/admin/catalog` | YAML, JSON, ZIP, filtre avancé |
| Communication | `/admin/communications` | aperçu e-mail |
| Rapports | `/admin/reports` | calcul KPI |
| Intégrations | `/admin/integrations` | test JDBC |
| Transfert commandes | `/admin/orders/transfer` | XML et transfert binaire |
| Panier mobile | `/account/mobile-sync` | synchronisation JSON |
| Paiement | `/payment` | tokenisation de carte simulée |
| Recherche | barre de recherche | recherche et tri |

## 3. Préparer les outils

### Postman

1. Créer une collection `VulnShop Lab`.
2. Définir une variable `baseUrl` à `http://localhost:8080`.
3. Faire une requête `POST {{baseUrl}}/login` avec le corps `x-www-form-urlencoded` :
   `username=admin`, `password=admin123`.
4. Laisser le gestionnaire de cookies Postman conserver `JSESSIONID`.
5. Dupliquer une requête normale avant de modifier ses champs ; cela rend la
   comparaison facile dans le rapport.

### Burp Suite Community

1. Lancer Burp, onglet **Proxy** puis activer l'interception.
2. Configurer le navigateur sur le proxy Burp.
3. Se connecter à VulnShop depuis le navigateur afin que Burp retienne la session.
4. Intercepter une action normale de l'interface.
5. Envoyer la requête vers **Repeater**.
6. Changer un seul champ à la fois et enregistrer requête/réponse.

### OWASP ZAP

1. Utiliser le proxy ZAP avec un navigateur de test.
2. Naviguer manuellement sur les pages de l'application.
3. Laisser le scan **passif** analyser les messages HTTP.
4. Pour les endpoints XML, ZIP et de désérialisation, éviter le scan actif et le
   fuzzing volumineux : la validation manuelle est plus contrôlée.
5. Exporter le rapport ZAP et associer chaque alerte à la preuve manuelle.

### Wireshark

Sous Windows, sélectionner l'interface `Npcap Loopback Adapter` si disponible.

Filtres utiles :

```text
tcp.port == 8080
```

```text
tcp.port == 3307
```

```text
tcp.port == 1389
```

Wireshark est particulièrement utile pour Log4j, MySQL et toute résolution
strictement locale effectuée dans le cadre du lab. Pour les autres cas, Burp ou
Postman donnent une preuve HTTP plus lisible.

## 4. Vérifier les versions Maven

Avant chaque groupe de tests, produire un inventaire :

```powershell
mvn dependency:tree > dependencies.txt
```

Pour une dépendance précise :

```powershell
mvn dependency:tree -Dincludes=org.apache.logging.log4j:log4j-core
```

Remplacer le couple `groupe:artefact` selon la bibliothèque étudiée.

---

## 5. Scénarios par dépendance

### 1 — Log4j Core 2.14.1

**Fonction métier :** recherche de produits.  
**Interface :** barre de recherche publique.  
**Route :** `GET /search?q=...` ; le paramètre `q` et le header `User-Agent` sont journalisés.

**Test interface**

1. Rechercher `LAB_LOG4J_001`.
2. Consulter la sortie console ou les logs applicatifs.
3. Refaire la recherche depuis un navigateur avec un User-Agent de test.

**Postman**

```http
GET {{baseUrl}}/search?q=LAB_LOG4J_001
User-Agent: VulnShop-Lab-Agent
```

**Burp** : envoyer la recherche dans Repeater, modifier séparément `q` et
`User-Agent`, puis corréler les valeurs avec les logs.

**Wireshark** : démarrer le listener passif local fourni par le projet puis
filtrer `tcp.port == 1389`. Une éventuelle activité réseau locale est un indice
à corréler ; elle ne constitue pas une preuve d'exécution de code.

**Preuve attendue :** entrée contrôlée journalisée + `log4j-core:2.14.1`
résolu par Maven.

---

### 2 — Commons Text 1.9

**Fonction métier :** prévisualisation d'un libellé de coupon.  
**Interface :** Administration → Promotions.  
**Route :** `POST /admin/coupons/preview` avec `label`.

**Test interface**

1. Saisir un libellé simple, par exemple `Bienvenue client`.
2. Prévisualiser et conserver la réponse.
3. Saisir une syntaxe d'interpolation non réseau, par exemple
   `Bienvenue ${name}`.
4. Comparer les deux résultats.

**Postman** : Body `x-www-form-urlencoded`, clé `label`.

**Burp** : remplacer uniquement la valeur de `label` dans Repeater ; observer
si elle est traitée comme du texte ou comme une expression.

**ZAP** : scan passif de la requête ; noter la présence de l'endpoint admin et
de paramètres contrôlés par le client.

**Preuve attendue :** l'entrée atteint `StringSubstitutor.createInterpolator()`.

---

### 3 — SnakeYAML 1.30

**Fonction métier :** import des paramètres de la boutique.  
**Interface :** Administration → Catalogue & imports.  
**Route :** `POST /admin/settings/import` avec `config`.

**Jeu de données normal**

```yaml
theme: dark
pageSize: 10
```

**Test interface**

1. Coller le YAML normal dans la zone Paramètres boutique.
2. Importer puis conserver le résultat.
3. Remplacer une valeur par une liste ou un objet YAML simple.
4. Vérifier les types acceptés et les messages d'erreur.

**Postman** : Body `x-www-form-urlencoded`, clé `config`, valeur YAML.

**Burp** : comparer un YAML plat et un YAML imbriqué. Ne pas soumettre de
notation de type Java ou de charge de construction d'objet.

**Preuve attendue :** le contrôleur appelle `new Yaml().load(config)` sans
liste blanche de clés ou types.

---

### 4 — XStream 1.4.5

**Fonction métier :** échange XML de commandes avec un outil interne.  
**Interface :** Administration → Transfert commandes.  
**Routes :** `GET /api/orders/xml/export`, `POST /api/orders/xml/import`.

**Test interface**

1. Cliquer sur Exporter les commandes et enregistrer le XML.
2. Modifier uniquement une valeur métier non sensible dans une copie.
3. Coller le XML dans Import XML.
4. Comparer la réponse avec l'import du document d'origine.

**Postman** : envoyer le XML en body raw avec le header
`Content-Type: application/xml`.

**Burp** : comparer un document XML normal avec un document qui contient une
propriété métier inattendue. Ne pas utiliser de gadget XStream.

**ZAP** : scan passif sur la réponse XML et le header Content-Type.

**Preuve attendue :** appel à `xstream.fromXML(xml)` sans restriction explicite
de types.

---

### 5 — Commons Collections 3.2.1 et désérialisation Java

**Fonction métier :** transfert binaire de commande.  
**Interface :** Administration → Transfert commandes.  
**Routes :** `GET /api/orders/export/1`, `POST /api/orders/import/vuln`.

**Test interface**

1. Cliquer sur Obtenir l'export de la commande 1.
2. Copier uniquement le champ `data` Base64 retourné.
3. Coller cette valeur dans Importer un transfert binaire.
4. Conserver la réponse qui confirme l'import d'un objet `Order`.

**Postman** : export `GET`, puis import avec body `x-www-form-urlencoded` :
`data=<base64 exportée>`.

**Burp** : sauvegarder la requête d'import et comparer l'endpoint sans filtre
avec son comportement attendu dans une version corrigée. Ne pas générer de
gadget Commons Collections.

**Preuve attendue :** `ObjectInputStream.readObject()` est atteignable et le
flux binaire client est désérialisé.

---

### 6 — Commons FileUpload 1.3.1

**Fonction métier :** ajout d'image à un produit.  
**Interface :** Administration → Catalogue & stock → icône d'upload d'un produit.  
**Route :** `POST /admin/product/upload`.

**Test interface**

1. Sélectionner une image JPEG ou PNG inoffensive.
2. Envoyer le formulaire pour le produit 1.
3. Vérifier que l'image est associée au produit.

**Postman** : Body `form-data` : `id=1`, `file=<fichier image>`.

**Burp** : observer le multipart ; modifier séparément le nom, l'extension et
le Content-Type en conservant un contenu bénin.

**ZAP** : scan passif sur la réponse multipart et les headers.

**Preuve attendue :** le serveur accepte le multipart, crée le fichier et met
à jour l'image du produit. Vérifier aussi les limites de taille et le nom
normalisé.

---

### 7 — Jackson Databind 2.13.2

**Fonction métier :** sérialisation des réponses JSON de Spring.  
**Route observable :** par exemple `GET /api/catalog/vuln`.

**Test**

1. Appeler l'endpoint depuis Postman.
2. Vérifier les headers `Content-Type: application/json`.
3. Chercher la version réelle avec Maven.
4. Examiner le code : aucun endpoint courant ne fournit un `ObjectMapper`
   permissif ou `activateDefaultTyping`.

**Postman/Burp/ZAP** : conserver une réponse JSON, les headers et les erreurs
éventuelles. ZAP peut relever les headers ou informations de version exposées.

**Wireshark** : non nécessaire ; le trafic HTTP local n'ajoute pas de preuve.

**Conclusion attendue :** dépendance vulnérable présente, mais pas de sink de
désérialisation Jackson non filtré confirmé dans le code actuel.

---

### 8 — MySQL Connector 8.0.11

**Fonction métier :** test de connexion à une source de données.  
**Interface :** Administration → Intégrations.  
**Route :** `POST /admin/datasource/test` avec `jdbcUrl`.

**Préparation** : utiliser uniquement MySQL local via Docker :

```powershell
docker compose up -d
```

**Valeur de test**

```text
jdbc:mysql://localhost:3307/vulnshop?useSSL=false
```

**Wireshark** : lancer la capture avant le test avec le filtre `tcp.port == 3307`.

**Postman/Burp** : envoyer la même URL JDBC, puis observer les erreurs et les
paramètres acceptés. Ne tester aucun hôte externe.

**Preuve attendue :** tentative de connexion locale, trafic MySQL observé et
absence de validation métier de l'URL JDBC.

---

### 9 — BouncyCastle 1.64

**Fonction métier :** tokenisation de carte pendant le paiement simulé.  
**Interface :** Paiement → Vérifier la carte.  
**Route :** `POST /account/card/tokenize` avec `card`.

**Test interface**

1. Saisir une valeur de démonstration, par exemple `4111111111111111`.
2. Cliquer Vérifier la carte.
3. Noter le token retourné.
4. Refaire strictement la même demande et comparer les tokens.

**Postman** : Body `x-www-form-urlencoded`, clé `card`.

**Burp** : rejouer deux requêtes identiques et comparer les réponses.

**Preuve attendue :** token stable pour même entrée, code AES/ECB et clé
statique. Ne jamais utiliser une carte réelle.

---

### 10 — Fastjson 1.2.24

**Fonction métier :** synchronisation du panier mobile.  
**Interface :** Mon compte → Synchronisation mobile.  
**Route :** `POST /api/cart/sync` avec body JSON.

**Jeu de données normal**

```json
{"product-1":2,"product-2":1}
```

**Test interface**

1. Synchroniser le JSON normal.
2. Ajouter un champ simple inattendu, par exemple `"source":"mobile"`.
3. Comparer le résumé retourné.

**Postman** : Body raw, type JSON.

**Burp** : modifier progressivement les clés, valeurs et objets imbriqués sans
faire de document géant ni de métadonnée de type Java.

**Preuve attendue :** appel à `JSON.parse(body)` et absence de DTO de panier
strict.

---

### 11 — Guava 24.1.1-jre

**Fonction métier :** création du résumé du panier synchronisé.  
**Interface/route :** Mon compte → Synchronisation mobile, `POST /api/cart/sync`.

**Test**

1. Envoyer un JSON avec plusieurs clés.
2. Vérifier que les noms d'articles sont joints dans `items`.
3. Essayer un objet vide puis un objet avec une valeur nulle.

**Postman/Burp** : réutiliser les requêtes Fastjson et comparer la chaîne
retournée.

**Preuve attendue :** `Joiner.on(" | ").skipNulls()` est atteint. La présence
de Guava n'est pas une preuve de CVE exploitable : documenter ce résultat comme
reachability fonctionnelle uniquement.

---

### 12 — Commons BeanUtils 1.9.3

**Fonction métier :** aperçu d'une mise à jour rapide de produit.  
**Interface :** Administration → modifier un produit → Aperçu de mise à jour rapide.  
**Route :** `POST /admin/product/quick-update`.

**Test interface**

1. Saisir un nom et un prix normaux.
2. Vérifier le résumé retourné.
3. Depuis Burp Repeater, ajouter un champ métier qui n'est pas affiché dans le
   formulaire, par exemple `stock` ou `category`.
4. Vérifier la réponse et les erreurs.

**Postman** : Body `x-www-form-urlencoded` avec `name` et `price`.

**Preuve attendue :** `BeanUtils.populate()` reçoit l'ensemble des paramètres
du client sans DTO ou liste blanche visible.

---

### 13 — dom4j 2.1.1

**Fonction métier :** validation du format XML de commande.  
**Interface :** Administration → Transfert commandes → Vérifier le format XML.  
**Route :** `POST /api/orders/xml/parse` avec `Content-Type: text/plain`.

**XML normal**

```xml
<order><id>1</id><status>NEW</status></order>
```

**Test**

1. Vérifier ce XML depuis l'interface.
2. Dans Burp, comparer le XML normal avec un XML contenant une déclaration
   `DOCTYPE` vide, sans entité externe ni URI.
3. Noter si la déclaration est rejetée, acceptée ou produit une erreur.

**Wireshark** : utile seulement pour une résolution volontairement locale et
contrôlée ; ne lire aucun fichier système et ne contacter aucun service externe.

**Preuve attendue :** `new SAXReader()` est utilisé sans désactivation explicite
des DTD et entités externes.

---

### 14 — Groovy 3.0.9

**Fonction métier :** règle de remise.  
**Interface :** Administration → Promotions & livraison.  
**Route :** `POST /admin/promotions/preview`.

**Valeur de test**

```text
subtotal > 1000 ? 10 : 0
```

**Test**

1. Définir un sous-total de `1200` puis calculer la remise.
2. Refaire le test avec `500`.
3. Vérifier que le résultat change comme la règle.

**Postman/Burp** : modifier `discountRule` et `subtotal` séparément.

**Preuve attendue :** `GroovyShell.evaluate()` évalue directement une règle
contrôlée par le client. Rester sur les calculs arithmétiques et les variables
métier ; ne pas appeler de classes ou commandes système.

---

### 15 — MVEL 2.4.4.Final

**Fonction métier :** calcul de frais de livraison.  
**Interface :** Administration → Promotions & livraison.  
**Route :** `POST /admin/shipping/preview`.

**Valeur de test**

```text
weight * 4.5
```

**Test**

1. Saisir `weight=2`.
2. Calculer le résultat.
3. Changer seulement le poids à `3` et comparer.

**Postman/Burp** : envoyer `feeRule` et `weight` en formulaire ; vérifier si
une expression invalide dévoile des détails d'implémentation.

**Preuve attendue :** `MVEL.eval()` reçoit une règle contrôlée par le client et
un contexte contenant `weight`.

---

### 16 — json-smart 2.3

**Fonction métier :** validation d'un catalogue fournisseur JSON.  
**Interface :** Administration → Catalogue & imports.  
**Route :** `POST /admin/catalog/import` avec `data`.

**Valeur de test**

```json
{"name":"Produit démo","price":999,"stock":5}
```

**Test**

1. Vérifier le JSON normal.
2. Ajouter une propriété `metadata` non prévue.
3. Essayer une valeur `null` et un petit tableau.

**Postman** : Body `x-www-form-urlencoded`, clé `data` contenant le JSON.

**Burp/ZAP** : observer les erreurs de parsing et la validation absente de
schéma. Ne pas générer de JSON extrêmement profond ou volumineux.

**Preuve attendue :** `JSONValue.parse(data)` est atteignable et les structures
ne sont pas validées par un schéma métier.

---

### 17 — Commons Compress 1.20

**Fonction métier :** import en masse d'images produit.  
**Interface :** Administration → Catalogue & imports.  
**Route :** `POST /admin/catalog/import-images`.

**Préparation**

Créer une archive contenant uniquement une image de test :

```powershell
Compress-Archive -Path .\image.jpg -DestinationPath .\images.zip
```

**Test interface**

1. Sélectionner `images.zip`.
2. Importer et conserver la liste `importedFiles`.
3. Vérifier que chaque chemin est sous `uploads/catalog`.

**Burp** : sauvegarder le multipart et contrôler le nom de l'archive.

**ZAP** : scan passif uniquement.

**Preuve attendue :** le code construit la destination avec le nom interne de
l'archive sans normalisation explicite. La démonstration doit se limiter à
vérifier le contrôle de préfixe dans un dossier temporaire de laboratoire.

---

### 18 — OGNL 3.1.12

**Fonction métier :** tri de la recherche produit.  
**Interface :** page de recherche / barre de recherche.  
**Route :** `GET /search?q=pc&sortBy=...`.

**Test**

1. Rechercher `pc` avec `sortBy=price`.
2. Refaire avec `sortBy=name`, puis `sortBy=stock`.
3. Comparer l'ordre des produits.
4. Dans Burp, envoyer une propriété inexistante et noter le comportement.

**Postman**

```http
GET {{baseUrl}}/search?q=pc&sortBy=price
```

**Preuve attendue :** `Ognl.parseExpression(sortBy)` interprète la valeur au
lieu d'utiliser une liste blanche de champs de tri.

---

### 19 — Commons JXPath 1.3

**Fonction métier :** filtre avancé du catalogue.  
**Interface :** Administration → Catalogue & imports.  
**Route :** `GET /search/advanced?filter=...`.

**Test**

1. Utiliser le filtre fourni par défaut : `/`.
2. Depuis Burp Repeater, comparer avec un chemin différent et un chemin
   invalide.
3. Enregistrer les messages d'erreur et les données éventuellement renvoyées.

**Postman**

```http
GET {{baseUrl}}/search/advanced?filter=/
```

**Preuve attendue :** `JXPathContext.getValue(filter)` est atteint avec une
expression contrôlée par le client. Ne pas tenter d'accès aux classes Java.

---

### 20 — Velocity 2.2

**Fonction métier :** aperçu d'e-mail de confirmation de commande.  
**Interface :** Administration → Communication.  
**Route :** `POST /admin/email/preview` avec `template`.

**Modèle normal**

```text
Bonjour $customer,
Votre commande $orderId est en préparation.
```

**Test interface**

1. Prévisualiser le modèle normal.
2. Vérifier que les variables métier sont résolues.
3. Modifier le texte autour des variables, sans appeler d'objet Java.

**Postman** : Body `x-www-form-urlencoded`, clé `template`.

**Burp** : comparer une chaîne simple et un modèle utilisant les variables
`$customer` et `$orderId`.

**Preuve attendue :** le serveur appelle `VelocityEngine.evaluate()` sur un
template fourni par le client avec un contexte métier exposé.

---

## 6. Utilisation de ZAP et Burp dans le rapport

Pour chaque page interface :

1. Exécuter d'abord une action normale dans le navigateur.
2. Dans Burp, sauvegarder la requête d'origine dans un fichier texte.
3. Utiliser Repeater pour ne changer qu'un seul paramètre.
4. Dans ZAP, conserver les alertes passives et les réponses analysées.
5. Ne pas confondre une alerte automatisée avec une preuve d'exploitabilité :
   joindre la trace métier et la réponse applicative.

## 7. Comparaison avec le profil corrigé

Après les preuves sur la configuration vulnérable, arrêter l'application puis
lancer :

```powershell
mvn -Pfixed spring-boot:run
```

Rejouer exactement les mêmes tests et noter :

- les versions Maven modifiées ;
- les fonctionnalités toujours accessibles ;
- les entrées désormais rejetées ;
- les vulnérabilités qui restent dues au code applicatif, même après mise à jour
  de la dépendance.

## 8. Checklist de fin de séance

- [ ] Toutes les captures utilisent `localhost` et des données fictives.
- [ ] Chaque requête est associée à une fonctionnalité métier visible.
- [ ] Chaque dépendance possède sa version Maven confirmée.
- [ ] Les résultats distinguent présence, reachability et exploitabilité.
- [ ] Aucun fichier système, secret, service externe ou carte réelle n'a été utilisé.
- [ ] Les résultats vulnérables et corrigés sont comparés lorsque pertinent.
