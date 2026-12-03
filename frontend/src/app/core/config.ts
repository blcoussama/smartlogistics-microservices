/** Adresses vues par le navigateur (identiques en local et dans le docker-compose). */
export const CONFIG = {
  apiUrl: 'http://localhost:8080',
  wsUrl: 'ws://localhost:8080/ws',
  keycloak: { url: 'http://localhost:8180', realm: 'smartlogistics', clientId: 'smartlogistics-web' },
};
