# Portail EDR

Portail de demande et de délivrance de l'état des droits réels (Conservation foncière, DGID).
Le prototype statique se trouve dans `prototype/` et est publié sur GitHub Pages.

## Lancer en local

Prérequis : Java 25 (`JAVA_HOME` doit pointer dessus) et Docker.

```bash
cp .env.example .env        # puis choisir un mot de passe
docker compose up -d postgres   # démarre PostgreSQL 18 seul
./mvnw spring-boot:run      # démarre l'application sur http://localhost:8080
```

L'état de l'application est visible sur http://localhost:8080/actuator/health.

### Comptes de démonstration (profil dev)

Pour disposer d'un compte par rôle en local, démarrer avec le profil `dev` :

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Trois comptes **fictifs** sont alors créés s'ils n'existent pas (mot de passe : `demo-edr-2026`, défini dans `application-dev.properties`) :

| Rôle | Adresse e-mail |
|---|---|
| Notaire | m.fall@exemple.sn |
| Conservateur (Bureau de Dakar-Plateau) | m.diop@exemple.sn |
| Administrateur | a.ba@exemple.sn |

Ce profil ne doit jamais être activé en production : hors du profil `dev`, aucun compte de démonstration n'est créé.

## Lancer avec Docker Compose (application et base)

Prérequis : Docker avec le plugin Compose. Java n'est pas nécessaire : l'image est construite dans Docker.

```bash
cp .env.example .env        # puis choisir le mot de passe de la base et le premier administrateur
docker compose up -d --build
docker compose ps           # attendre l'état "healthy" des deux services
curl http://localhost:8080/actuator/health
```

L'application est servie sur http://localhost:8080 (autre port : `PORTAIL_PORT` dans `.env`).
Elle ne démarre qu'une fois PostgreSQL prêt. Les données sont gardées dans deux volumes nommés :
`postgres-data` (la base) et `fichiers` (pièces déposées et résultats). `docker compose down` les conserve ;
`docker compose down -v` les supprime.

Le profil `dev` n'est jamais activé par Compose : aucun compte de démonstration n'est créé et les codes SMS
n'apparaissent pas dans le journal.

### Premier administrateur

Une base neuve ne contient aucun compte, et les comptes ne sont créés que par un administrateur.
Renseigner dans `.env`, avant le premier démarrage :

```
PORTAIL_ADMIN_EMAIL=admin@exemple.sn
PORTAIL_ADMIN_MOT_DE_PASSE=un-mot-de-passe-d-au-moins-8-caracteres
```

Au démarrage, si aucun administrateur n'existe, ce compte est créé (mot de passe haché par BCrypt) et la
création est inscrite au journal. S'il existe déjà un administrateur, ou si l'une des deux valeurs manque,
rien n'est créé. Il n'y a aucun mot de passe par défaut. Après la première connexion, corriger le nom et le
téléphone du compte depuis la page Profils ; les deux lignes peuvent alors être vidées.

### Mode démonstration

Les SMS sont simulés. Pour une démonstration, sans accès au journal du serveur, mettre dans `.env` :

```
PORTAIL_DEMO_AFFICHER_CODE_SMS=true
```

puis `docker compose up -d`. Les pages de saisie du code (dépôt d'une demande et suivi) affichent alors le
code simulé dans un encadré « Mode démonstration : code simulé ». La valeur par défaut est `false` : les pages
n'affichent rien. Ne jamais l'activer sur un portail ouvert au public, puisque le code ne vérifierait plus rien.

### Expiration des demandes non payées

Une tâche planifiée passe au statut « Expirée » toute demande « Disponible » dont le délai de paiement
(7 jours) est dépassé, avec une notification et une ligne de journal. Elle tourne au démarrage puis toutes
les heures (`portail.expiration.intervalle`).

## Tests

Tests (Docker doit tourner, une base PostgreSQL jetable est créée par Testcontainers) :

```bash
./mvnw verify
```
