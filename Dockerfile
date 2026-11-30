# Image de l'application, en deux etapes.
# 1. Construction : JDK 25 et le Maven Wrapper du depot (meme version de Maven qu'en local et en CI).
#    Les tests ne sont pas lances ici : ils demarrent un PostgreSQL avec Testcontainers, donc Docker,
#    indisponible pendant la construction d'une image. Ils tournent avec ./mvnw verify et en CI.
# 2. Execution : JRE 25 seulement (pas de compilateur ni de Maven), utilisateur sans droits root.

FROM eclipse-temurin:25-jdk AS construction
WORKDIR /construction
# dependances d'abord : cette couche reste en cache tant que pom.xml ne change pas
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw --batch-mode --quiet dependency:go-offline
COPY src src
RUN ./mvnw --batch-mode --quiet -DskipTests package \
    && cp target/portail-edr-*.jar application.jar

FROM eclipse-temurin:25-jre
# utilisateur dedie, sans droits root ; dossier des pieces deposees (volume UPLOAD_DIR) a son nom
RUN groupadd --system portail \
    && useradd --system --gid portail --home-dir /application --shell /usr/sbin/nologin portail \
    && mkdir -p /application /var/lib/portail-edr/fichiers \
    && chown portail:portail /var/lib/portail-edr/fichiers
WORKDIR /application
COPY --from=construction /construction/application.jar application.jar
USER portail
ENV UPLOAD_DIR=/var/lib/portail-edr/fichiers
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/application/application.jar"]
