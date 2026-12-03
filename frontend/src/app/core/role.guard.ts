import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { Role } from './models';

/** Garde de route : rôles autorisés dans route.data.roles ; sinon redirection vers la page d'accueil du rôle. */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const roles = (route.data?.['roles'] ?? []) as Role[];
  return roles.length === 0 || auth.hasAny(...roles) ? true : inject(Router).parseUrl(homeFor(auth));
};

export const homeGuard: CanActivateFn = () => inject(Router).parseUrl(homeFor(inject(AuthService)));

function homeFor(auth: AuthService): string {
  return auth.isManager() ? '/dashboard' : '/shipments';
}
