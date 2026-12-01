# Multi-stage, utilisateur non-root. (La cible est vulnérable ; le CONTENEUR, lui,
# applique les bonnes pratiques — c'est le sens du durcissement "autour" de la cible.)

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -DskipTests dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests clean package

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
# Dossier d'écriture pour la leçon de traversée de répertoires (factures).
RUN mkdir -p /app/data/invoices && chown -R app:app /app
USER app
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
