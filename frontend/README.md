# SmartLogistics — interface web (Angular 22)

Application monopage en composants autonomes et signaux (sans zone.js), connectée à Keycloak (OpenID Connect, code + PKCE)
et à la Gateway (`http://localhost:8080`).

| Rôle | Écrans |
|---|---|
| Administrateur, répartiteur | tableau de bord (Chart.js), expéditions (création avec devis gRPC, affectation, statuts), carte en direct (Leaflet + STOMP/WebSocket) avec pilotage du simulateur GPS, flotte, clients, factures (PDF), notifications, rapports Spring Batch |
| Client | ses expéditions (création, suivi en direct, annulation), ses factures, ses notifications |
| Chauffeur | ses livraisons (enlèvement, départ, livraison), ses notifications |

```bash
npm ci
npx ng serve            # http://localhost:4200 (la pile Docker doit tourner : Gateway + Keycloak)
npx ng build            # production → dist/frontend/browser (image nginx : voir Dockerfile)
```
