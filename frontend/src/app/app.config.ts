import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import { ApplicationConfig, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import {
  AutoRefreshTokenService, INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, UserActivityService, createInterceptorCondition,
  includeBearerTokenInterceptor, provideKeycloak, withAutoRefreshToken, IncludeBearerTokenCondition,
} from 'keycloak-angular';
import { provideCharts, withDefaultRegisterables } from 'ng2-charts';
import { routes } from './app.routes';
import { CONFIG } from './core/config';
import { retryInterceptor } from './core/retry.interceptor';

registerLocaleData(localeFr);

/** Le jeton n'est joint qu'aux appels vers la Gateway. */
const gatewayCondition = createInterceptorCondition<IncludeBearerTokenCondition>({
  urlPattern: /^http:\/\/localhost:8080(\/.*)?$/i,
});

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // Connexion OpenID Connect (code + PKCE S256) : l'application n'affiche rien avant l'authentification Keycloak.
    provideKeycloak({
      config: CONFIG.keycloak,
      initOptions: { onLoad: 'login-required', pkceMethod: 'S256', checkLoginIframe: false },
      features: [withAutoRefreshToken({ onInactivityTimeout: 'logout', sessionTimeout: 3_600_000 })],
      providers: [AutoRefreshTokenService, UserActivityService],
    }),
    { provide: INCLUDE_BEARER_TOKEN_INTERCEPTOR_CONFIG, useValue: [gatewayCondition] },
    provideHttpClient(withInterceptors([includeBearerTokenInterceptor, retryInterceptor])),
    provideRouter(routes, withComponentInputBinding()),
    provideCharts(withDefaultRegisterables()),
    { provide: LOCALE_ID, useValue: 'fr-FR' },
  ],
};
