import { Injectable, computed, inject, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { Role } from './models';

/** Utilisateur connecté (jeton Keycloak) : nom, rôles du realm, identifiants métier. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = inject(Keycloak);
  private readonly parsed = signal(this.keycloak.tokenParsed);

  readonly username = computed(() => this.parsed()?.['preferred_username'] as string ?? '');
  readonly fullName = computed(() => {
    const t = this.parsed();
    return t ? `${t['given_name'] ?? ''} ${t['family_name'] ?? ''}`.trim() || this.username() : '';
  });
  readonly roles = computed<Role[]>(() =>
    ((this.parsed()?.realm_access?.roles ?? []) as string[]).filter((r): r is Role => ['ADMIN', 'DISPATCHER', 'CLIENT', 'DRIVER'].includes(r)));
  readonly mainRole = computed<Role>(() => this.roles()[0] ?? 'CLIENT');
  readonly isManager = computed(() => this.hasAny('ADMIN', 'DISPATCHER'));

  constructor() {
    this.keycloak.onAuthRefreshSuccess = () => this.parsed.set(this.keycloak.tokenParsed);
  }

  hasAny(...roles: Role[]): boolean {
    return roles.some((r) => this.roles().includes(r));
  }

  /** Jeton courant, rafraîchi s'il expire dans moins de 30 s (utilisé pour la connexion WebSocket). */
  async token(): Promise<string> {
    await this.keycloak.updateToken(30);
    return this.keycloak.token ?? '';
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: window.location.origin });
  }
}
