# VulnShop — application cible volontairement vulnérable (SBOM · Reachability · Exposure)

Application **Spring Boot délibérément vulnérable**, utilisée comme **application cible**
du projet PFE *« Framework intelligent d'analyse et de priorisation des vulnérabilités
des dépendances logicielles, basé sur SBOM, Reachability Analysis et Exposure Analysis »*.

VulnShop **n'est pas le framework** : c'est l'application que le framework analyse. Elle lui
fournit des entrées réalistes — un `pom.xml` aux dépendances anciennes (CVE réelles), une
SBOM CycloneDX, et des sorties de scanners (OWASP Dependency-Check, Trivy).

>  **LAB ISOLÉ UNIQUEMENT.** Vulnérabilités intentionnelles. Ne jamais exposer sur un
> réseau public — lier à `localhost`.

## Démarrer

```bash
# Prérequis : Java 17, Maven
mvn spring-boot:run
```
Boutique : http://localhost:8080/  ·  Console H2 : http://localhost:8080/h2-console

### Docker (pour le scan d'image Trivy)
```bash
docker build -t vulnshop:1.0.0 .
docker run --rm -p 127.0.0.1:8080:8080 vulnshop:1.0.0
```

## Rôle dans le framework

| Entrée produite par VulnShop            | Fichier / commande                                   | Étape du framework       |
|-----------------------------------------|------------------------------------------------------|--------------------------|
| Dépendances Maven (directes + transit.) | `pom.xml`, `reports/dependency-tree.txt`             | Inventaire               |
| SBOM CycloneDX                          | `reports/bom.json`, `reports/bom.xml`                | Parsing SBOM             |
| Vulnérabilités (SCA)                    | `reports/trivy-image.txt`, `reports/cve-inventory.md`| Détection CVE (OSV/NVD)  |
| Priorisation initiale                   | `reports/matrice-priorisation.docx`                  | Risk Engine              |
| Classes compilées + classpath          | `target/classes/`, `mvn dependency:build-classpath`  | Reachability (call graph)|
| Endpoints REST + config Spring Security | `src/main/java/com/vulnshop/controller/`             | Exposure                 |

### Générer / régénérer la SBOM
```bash
mvn org.cyclonedx:cyclonedx-maven-plugin:makeAggregateBom
# -> target/bom.json + target/bom.xml
```

## Dépendances vulnérables (avant / après)

Le `pom.xml` épingle des versions anciennes porteuses de CVE réelles (p. ex. `log4j-core`
2.14.1 → Log4Shell, `commons-text`, `snakeyaml`, `xstream`…). Le profil `fixed` remonte
toutes les versions corrigées, pour comparer un même composant **vulnérable vs corrigé** :
```bash
mvn -Pfixed clean package
```

## Comptes de démo
| Utilisateur | Mot de passe | Rôle |
|---|---|---|
| admin | admin123 | ADMIN |
| zineb | password1 | USER |

## Structure
```
vulnshop/
├── pom.xml                 # deps anciennes (CVE) + plugins CycloneDX / Dependency-Check
├── Dockerfile · docker-compose.yml
├── src/main/
│   ├── java/com/vulnshop/  # controller (endpoints), model, repository, service, config
│   └── resources/          # application.yml, templates/, static/
└── reports/                # entrées du framework
    ├── bom.json · bom.xml                          # SBOM CycloneDX
    ├── cve-inventory.md                            # inventaire CVE
    ├── dependency-tree.txt · dependency-list.txt · resolved-dependencies.txt · effective-pom.xml
    ├── trivy-image.txt                             # scan Trivy (image)
    ├── matrice-priorisation.docx                   # CVSS + EPSS + KEV + Reachability + Exposure
    └── inventaire-dependances*.docx
```
