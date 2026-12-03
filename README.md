# SmartLogistics

Plateforme de gestion d'expéditions et de suivi de flotte en temps réel, en **architecture microservices**
(Spring Boot 3.5, Spring Cloud 2025.0, Angular 22). Projet de fin de module JEE — EMSI Tanger, 5DDSIT 26-27 —
sujet n° 5 « SmartLogistics », réalisé en travail individuel par **BELCADI Oussama**.

Un client demande un devis (calculé par un moteur de tarification **gRPC**), crée une expédition, le répartiteur affecte
un véhicule et un chauffeur (disponibilité vérifiée par **OpenFeign + Resilience4J**), le camion part : son boîtier GPS
publie sa position en **MQTT**, **Kafka Streams** calcule l'heure d'arrivée et détecte les retards, la carte **Angular**
se met à jour en **WebSocket**. À la livraison, la facture **PDF** est émise automatiquement (événement **Kafka**), le
client est prévenu par e-mail (**RabbitMQ** + **Spring Cloud Stream**), et un job **Spring Batch** produit chaque nuit le
rapport d'activité.

![Tableau de bord](docs/images/01_dashboard.png)

## Sommaire

1. [Architecture](#architecture)
2. [Technologies](#technologies)
3. [Démarrer sur une nouvelle machine](#démarrer-sur-une-nouvelle-machine)
4. [Comptes et adresses](#comptes-et-adresses)
5. [Sécurité](#sécurité)
6. [Scénario de démonstration](#scénario-de-démonstration)
7. [Tests](#tests)
8. [Structure du dépôt](#structure-du-dépôt)
9. [Documentation](#documentation)

## Architecture

![Architecture](docs/uml/png/architecture.png)

| Module | Port | Rôle | Technologies clés |
|---|---|---|---|
| `infrastructure/config-server` | 8888 | configuration centralisée (`config-repo/`) | Spring Cloud Config |
| `infrastructure/discovery-server` | 8761 | annuaire des services | Eureka |
| `infrastructure/api-gateway` | 8080 | point d'entrée unique : routage `lb://`, JWT, CORS, limitation de débit, circuit breakers, Swagger agrégé | Spring Cloud Gateway (WebFlux), OAuth2 Resource Server, Redis, Resilience4J |
| `services/client-service` | 8081 | clients (expéditeurs) | JPA, PostgreSQL `clients_db`, Flyway |
| `services/fleet-service` | 8082 | véhicules et chauffeurs, missions pilotées par événements | JPA, PostgreSQL `fleet_db`, consommateur Kafka |
| `services/shipment-service` | 8083 | expéditions, machine à états, affectations | OpenFeign + Resilience4J (Retry, CircuitBreaker), client gRPC, producteur Kafka, RabbitMQ, GraphQL, PostgreSQL `shipments_db` |
| `services/tracking-service` | 8084 | suivi GPS, ETA, retards | Spring Integration MQTT, Kafka Streams (KTable, jointure, Processor API, requêtes interactives), MongoDB, STOMP/WebSocket |
| `services/billing-service` | 8085 (gRPC 9090) | tarification et factures | serveur gRPC (Spring gRPC) sécurisé par JWT, consommateur Kafka, OpenPDF, PostgreSQL `billing_db` |
| `services/notification-service` | 8086 | e-mails et journal des envois | Spring Cloud Stream + Function (binders RabbitMQ et Kafka), file d'erreurs (DLQ), SMTP |
| `services/report-service` | 8087 | rapports quotidiens | Spring Batch (chunk + tasklet), modèle de lecture CQRS alimenté par Kafka, PostgreSQL `reports_db` |
| `tools/vehicle-simulator` | 8088 | boîtiers GPS simulés | client MQTT Paho, consommateur Kafka |
| `shared/events`, `shared/pricing-proto`, `shared/service-starter` | — | événements partagés, contrat protobuf, auto-configuration commune (sécurité, erreurs, Swagger, propagation du jeton) | records Java, protobuf, Spring Boot auto-configuration |
| `frontend` | 4200 | interface web par rôle | Angular 22 (signaux, zoneless), keycloak-angular, Chart.js, Leaflet, STOMP |

Communication **synchrone** : REST (via la Gateway), OpenFeign (shipment → client, fleet), gRPC (shipment → billing).
Communication **asynchrone** : Kafka (faits métier `shipment.events`, positions `tracking.positions`, `tracking.live`,
alertes `tracking.alerts`), RabbitMQ (commandes de notification, échange `notifications`), MQTT (boîtiers GPS).

## Technologies

Java 21 · Spring Boot 3.5.16 · Spring Cloud 2025.0.3 (Gateway, Eureka, Config, OpenFeign, CircuitBreaker, Stream,
Function) · Resilience4J · Spring Security OAuth2 · Keycloak 26.4 · Spring gRPC 0.12 / protobuf · Spring Kafka /
Kafka Streams (Kafka 4.1 en KRaft) · RabbitMQ 4.1 · MQTT (Mosquitto 2, Spring Integration) · Spring Batch 5.2 ·
Spring for GraphQL · Spring Data JPA / PostgreSQL 17 / Flyway · Spring Data MongoDB 8 · Redis · WebSocket STOMP ·
OpenPDF · springdoc-openapi (Swagger) · Micrometer, Zipkin, Prometheus, Grafana · JUnit 5, Mockito, Testcontainers,
Awaitility, TopologyTestDriver · Postman / Newman · Docker / Docker Compose · GitHub Actions · Angular 22, Chart.js,
Leaflet.

## Démarrer sur une nouvelle machine

**Prérequis** : Docker Desktop (ou Docker Engine + Compose v2) avec **8 Go de mémoire** alloués au minimum, Git.
Rien d'autre : Java, Maven et Node ne servent qu'au développement, la compilation se fait dans les images Docker.

```bash
git clone https://github.com/blcoussama/smartlogistics-microservices.git smartlogistics
cd smartlogistics
docker compose -f deploy/docker-compose.yml up -d --build      # 1re fois : ~10 min (compilation + téléchargements)
```

Attendre que tout soit démarré (≈ 2 min après la fin du build) :

```bash
docker compose -f deploy/docker-compose.yml ps                 # config-server, discovery-server, keycloak : (healthy)
curl -s http://localhost:8761/eureka/apps -H 'Accept: application/json' | grep -o '"app":"[A-Z-]*"'   # 9 services
```

Puis ouvrir **http://localhost:4200** et se connecter (comptes ci-dessous). Pour un jeu de données de démonstration :

```bash
python3 deploy/scripts/demo_data.py        # expéditions dans tous les états, véhicules en route, facture encaissée
python3 deploy/scripts/demo_e2e.py         # scénario complet commenté (devis gRPC → livraison → facture → rapport)
```

Observabilité (facultatif) : `docker compose -f deploy/docker-compose.yml --profile observability up -d`
(Prometheus http://localhost:9091, Grafana http://localhost:3000).

Arrêt : `docker compose -f deploy/docker-compose.yml stop` (données conservées) ;
remise à zéro complète : `docker compose -f deploy/docker-compose.yml down -v`.

**Développement** (facultatif) : Java 21, Maven 3.9, Node 24. `mvn verify` compile et teste tous les modules
(Testcontainers a besoin de Docker) ; `cd frontend && npm ci && npx ng serve` lance l'interface sur le port 4200 avec la
pile Docker en arrière-plan (arrêter alors le conteneur `frontend`).

## Comptes et adresses

| Compte | Mot de passe | Rôle | Particularité |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | tout, dont grille tarifaire, encaissement, lancement du job Batch |
| `dispatcher` | `dispatcher123` | DISPATCHER | expéditions, affectations, flotte, clients, carte en direct |
| `client1` / `client2` | `client123` | CLIENT | rattachés aux clients n° 1 (Atlas Textiles) et n° 2 (Fès Céramiques) par le claim `client_id` |
| `driver1` / `driver2` | `driver123` | DRIVER | chauffeurs n° 1 et 2 (claim `driver_id`) |

Comptes et données **fictifs** (domaines `example.com`), réservés à la démonstration.

| Service | Adresse |
|---|---|
| Application web | http://localhost:4200 |
| API Gateway (+ Swagger agrégé) | http://localhost:8080 · http://localhost:8080/swagger-ui.html |
| GraphiQL (ajouter l’en-tête `Authorization: Bearer <jeton>`) | http://localhost:8080/graphiql |
| Keycloak (console : admin / admin) | http://localhost:8180 |
| Eureka | http://localhost:8761 |
| RabbitMQ (smartlogistics / smartlogistics) | http://localhost:15672 |
| Kafka UI | http://localhost:8090 |
| Mailpit (e-mails envoyés) | http://localhost:8025 |
| Zipkin (traces distribuées) | http://localhost:9411 |
| Grafana (profil observability) | http://localhost:3000 |

## Sécurité

**Ce qui est en place** : authentification Keycloak (OpenID Connect, code + PKCE), jeton JWT vérifié par la Gateway **et**
par chaque service, droits par rôle (`@PreAuthorize`) et contrôles de propriété (un client ne voit que ses données, un
chauffeur que ses livraisons), jeton relayé en Feign, gRPC et WebSocket, attributs `client_id` / `driver_id` et adresse
e-mail modifiables par l'administrateur seulement, limitation de débit (Redis), points `actuator` sensibles réservés,
ports Docker publiés sur `127.0.0.1` uniquement, conteneurs Java sans droits root, mises à jour de dépendances suivies
par Dependabot.

**Configuration de démonstration — à ne pas exposer telle quelle sur Internet** : mots de passe fictifs écrits dans
`deploy/` (comptes de démo, PostgreSQL, RabbitMQ, console Keycloak `admin`/`admin`, Grafana), Keycloak en mode `start-dev`
sans HTTPS, brokers (Kafka, RabbitMQ, MQTT anonyme, Redis, MongoDB) sans authentification ni TLS sur le réseau Docker
interne, client Keycloak `smartlogistics-postman` autorisant la connexion par mot de passe (tests automatisés), Swagger,
GraphiQL et métriques Prometheus accessibles sans jeton. Pour une mise en production : secrets dans un coffre (variables
d'environnement, Vault…), TLS partout, Keycloak en mode `start`, brokers authentifiés, client de test supprimé.

Signaler un problème : ouvrir une *issue* sur le dépôt.

## Scénario de démonstration

1. **client1** : *Nouvelle expédition* Tanger → Casablanca, 250 kg → *Calculer le prix* (moteur gRPC) → *Créer*.
2. **dispatcher** : ouvrir l'expédition → *Affecter* un véhicule et un chauffeur (vérifiés par Feign) → le véhicule
   passe « en mission » dans *Flotte* (événement Kafka).
3. **driver1** (ou le répartiteur) : *Colis enlevé* puis *Départ* → le simulateur GPS démarre ; la carte et l'ETA se
   mettent à jour en direct (MQTT → Kafka Streams → WebSocket).
4. Retard : créer une expédition avec une *livraison souhaitée* très proche (ex. dans 30 min pour Fès → Oujda), ou
   cliquer *Bouchon* dans *Carte en direct* → badge « Retard » et e-mail « risque de retard » (Mailpit).
5. *Livré* → facture émise (onglet *Factures*, PDF), e-mails dans Mailpit, véhicule de nouveau disponible.
6. **admin** : *Rapports* → *Générer le rapport du jour* (Spring Batch) → CSV téléchargeable.
7. Résilience : `docker compose -f deploy/docker-compose.yml stop billing-service` → un devis reste possible (tarif
   provisoire « estimation locale », repli du circuit breaker) ; `start billing-service` → retour au tarif gRPC.

## Tests

| Niveau | Outils | Où |
|---|---|---|
| Unitaires | JUnit 5, Mockito, AssertJ, TopologyTestDriver (Kafka Streams) | `*Test.java` (Surefire) |
| Intégration | Spring Boot Test, MockMvc, Testcontainers (PostgreSQL, Kafka, RabbitMQ, MongoDB, Mosquitto, Mailpit), Awaitility | `*IT.java` (Failsafe) |
| API de bout en bout | Postman / Newman, via la Gateway avec de vrais jetons Keycloak | `postman/`, rapport `docs/tests/newman/` |
| Scénario complet | script Python sur la pile Docker | `deploy/scripts/demo_e2e.py` |

```bash
mvn verify                                                     # tous les modules (Docker requis)
npx newman run postman/SmartLogistics.postman_collection.json -e postman/SmartLogistics.postman_environment.json
```

## Structure du dépôt

```
shared/            events (records Kafka/RabbitMQ), pricing-proto (contrat gRPC), service-starter (auto-configuration)
infrastructure/    config-server (+ config-repo/), discovery-server, api-gateway
services/          client, fleet, shipment, tracking, billing, notification, report
tools/             vehicle-simulator
frontend/          application Angular
deploy/            docker-compose.yml, Dockerfile.service, realm Keycloak, Mosquitto, Prometheus, Grafana, scripts
postman/           collection et environnement Postman
docs/              livrables PDF, UML (PlantUML + images), captures, rapports de tests
.github/workflows/ intégration continue
```

Branches : `main` (version livrée) ← `develop` (intégration) ← `feature/*` (une branche par service ou fonctionnalité,
fusionnées en `--no-ff`).

## Documentation

| Livrable | Fichier |
|---|---|
| Cahier des charges | `docs/livrables/01_Cahier_des_charges_SmartLogistics_BELCADI_Oussama.pdf` |
| Dossier de conception UML (+ justification du découpage) | `docs/livrables/02_Dossier_conception_UML_SmartLogistics_BELCADI_Oussama.pdf` |
| Documentation technique et guide d'installation | `docs/livrables/03_Documentation_technique_SmartLogistics_BELCADI_Oussama.pdf` |
| Rapport de tests | `docs/livrables/04_Rapport_de_tests_SmartLogistics_BELCADI_Oussama.pdf` |
| Présentation de soutenance | `docs/livrables/05_Presentation_SmartLogistics_BELCADI_Oussama.pptx` |
| Collection Postman | `postman/` (rapport Newman : `docs/tests/newman/newman-report.html`) |

Diagrammes sources dans `docs/uml/*.puml` (PlantUML), captures dans `docs/images/`.

---
Projet académique — données fictives.
