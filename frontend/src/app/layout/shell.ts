import { Component, computed, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { Role } from '../core/models';

interface NavItem { path: string; label: string; icon: string; roles: Role[]; }

const NAV: NavItem[] = [
  { path: '/dashboard', label: 'Tableau de bord', icon: '◧', roles: ['ADMIN', 'DISPATCHER'] },
  { path: '/shipments', label: 'Expéditions', icon: '▤', roles: ['ADMIN', 'DISPATCHER', 'CLIENT'] },
  { path: '/shipments', label: 'Mes livraisons', icon: '▤', roles: ['DRIVER'] },
  { path: '/live', label: 'Carte en direct', icon: '◉', roles: ['ADMIN', 'DISPATCHER'] },
  { path: '/fleet', label: 'Flotte', icon: '⛟', roles: ['ADMIN', 'DISPATCHER'] },
  { path: '/clients', label: 'Clients', icon: '☷', roles: ['ADMIN', 'DISPATCHER'] },
  { path: '/invoices', label: 'Factures', icon: '€', roles: ['ADMIN', 'DISPATCHER', 'CLIENT'] },
  { path: '/notifications', label: 'Notifications', icon: '✉', roles: ['ADMIN', 'DISPATCHER', 'CLIENT', 'DRIVER'] },
  { path: '/reports', label: 'Rapports', icon: '▦', roles: ['ADMIN', 'DISPATCHER'] },
];

const ROLE_LABELS: Record<Role, string> = { ADMIN: 'Administrateur', DISPATCHER: 'Répartiteur', CLIENT: 'Client', DRIVER: 'Chauffeur' };

@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <aside class="sidebar">
      <div class="brand"><span class="logo">SL</span><div><strong>SmartLogistics</strong><small>Transport &amp; suivi</small></div></div>
      <nav>
        @for (item of items(); track item.label) {
          <a [routerLink]="item.path" routerLinkActive="active"><span class="icon">{{ item.icon }}</span>{{ item.label }}</a>
        }
      </nav>
      <div class="me">
        <div class="avatar">{{ initials() }}</div>
        <div class="who"><strong>{{ auth.fullName() }}</strong><small>{{ roleLabel() }}</small></div>
        <button class="ghost logout" (click)="auth.logout()" title="Se déconnecter" aria-label="Se déconnecter"><svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg></button>
      </div>
    </aside>
    <main class="content"><router-outlet /></main>
  `,
  styles: [`
    :host { display: grid; grid-template-columns: 250px 1fr; min-height: 100vh; }
    .sidebar { background: var(--ink); color: #cfd8e3; display: flex; flex-direction: column; padding: 18px 14px; position: sticky; top: 0; height: 100vh; }
    .brand { display: flex; gap: 10px; align-items: center; padding: 4px 8px 22px; }
    .brand strong { color: #fff; display: block; font-size: 16px; }
    .brand small { color: #8fa1b5; font-size: 12px; }
    .logo { background: var(--brand); color: #fff; font-weight: 800; border-radius: 10px; width: 38px; height: 38px; display: grid; place-items: center; }
    nav { display: flex; flex-direction: column; gap: 2px; flex: 1; }
    nav a { color: #cfd8e3; text-decoration: none; padding: 10px 12px; border-radius: 8px; display: flex; gap: 10px; align-items: center; font-size: 14px; }
    nav a:hover { background: #1e2b3a; color: #fff; }
    nav a.active { background: var(--brand); color: #fff; }
    .icon { width: 18px; text-align: center; opacity: .9; }
    .me { display: flex; align-items: center; gap: 10px; border-top: 1px solid #243344; padding-top: 14px; }
    .avatar { background: #2b3d52; color: #fff; border-radius: 50%; width: 36px; height: 36px; display: grid; place-items: center; font-weight: 700; font-size: 13px; }
    .who { flex: 1; min-width: 0; } .who strong { color: #fff; display: block; font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    .who small { color: #8fa1b5; font-size: 12px; }
    .me .logout { color: #cfd8e3; background: transparent; border-color: #2b3d52; padding: 7px 9px; display: grid; place-items: center; }
    .content { padding: 28px 32px; min-width: 0; }
  `],
})
export class Shell {
  protected readonly auth = inject(AuthService);
  protected readonly items = computed(() => NAV.filter((i) => i.roles.some((r) => this.auth.roles().includes(r))));
  protected readonly roleLabel = computed(() => this.auth.roles().map((r) => ROLE_LABELS[r]).join(', '));
  protected readonly initials = computed(() => this.auth.fullName().split(' ').map((p) => p[0]).join('').slice(0, 2).toUpperCase());
}
