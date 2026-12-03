import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { retry, throwError, timer } from 'rxjs';

/**
 * Résilience côté client : une lecture (GET) qui reçoit 503 (repli du circuit breaker de la Gateway, service en
 * redémarrage) ou une erreur réseau est relancée deux fois, à 1,5 s puis 3 s d'intervalle.
 */
export const retryInterceptor: HttpInterceptorFn = (req, next) =>
  req.method !== 'GET' ? next(req) : next(req).pipe(retry({
    count: 2,
    delay: (err: HttpErrorResponse, attempt) => (err.status === 503 || err.status === 0) ? timer(1500 * attempt) : throwError(() => err),
  }));
