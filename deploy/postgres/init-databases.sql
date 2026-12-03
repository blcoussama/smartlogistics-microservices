-- Une base par microservice (« database per service »), plus celle de Keycloak, dans un même serveur PostgreSQL.
CREATE DATABASE clients_db;
CREATE DATABASE fleet_db;
CREATE DATABASE shipments_db;
CREATE DATABASE billing_db;
CREATE DATABASE notifications_db;
CREATE DATABASE reports_db;
CREATE DATABASE keycloak_db;
