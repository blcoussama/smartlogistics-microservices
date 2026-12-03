import { Routes } from '@angular/router';
import { homeGuard, roleGuard } from './core/role.guard';
import { Shell } from './layout/shell';

const MANAGERS = ['ADMIN', 'DISPATCHER'];

export const routes: Routes = [
  {
    path: '',
    component: Shell,
    children: [
      { path: '', pathMatch: 'full', canActivate: [homeGuard], children: [] },
      { path: 'dashboard', canActivate: [roleGuard], data: { roles: MANAGERS }, title: 'Tableau de bord',
        loadComponent: () => import('./pages/dashboard').then((m) => m.Dashboard) },
      { path: 'shipments', title: 'Expéditions', loadComponent: () => import('./pages/shipments-list').then((m) => m.ShipmentsList) },
      { path: 'shipments/new', canActivate: [roleGuard], data: { roles: [...MANAGERS, 'CLIENT'] }, title: 'Nouvelle expédition',
        loadComponent: () => import('./pages/shipment-new').then((m) => m.ShipmentNew) },
      { path: 'shipments/:id', title: 'Expédition', loadComponent: () => import('./pages/shipment-detail').then((m) => m.ShipmentDetail) },
      { path: 'live', canActivate: [roleGuard], data: { roles: MANAGERS }, title: 'Carte en direct',
        loadComponent: () => import('./pages/live-map').then((m) => m.LiveMap) },
      { path: 'fleet', canActivate: [roleGuard], data: { roles: MANAGERS }, title: 'Flotte',
        loadComponent: () => import('./pages/fleet').then((m) => m.Fleet) },
      { path: 'clients', canActivate: [roleGuard], data: { roles: MANAGERS }, title: 'Clients',
        loadComponent: () => import('./pages/clients').then((m) => m.Clients) },
      { path: 'invoices', canActivate: [roleGuard], data: { roles: [...MANAGERS, 'CLIENT'] }, title: 'Factures',
        loadComponent: () => import('./pages/invoices').then((m) => m.Invoices) },
      { path: 'notifications', title: 'Notifications', loadComponent: () => import('./pages/notifications').then((m) => m.Notifications) },
      { path: 'reports', canActivate: [roleGuard], data: { roles: MANAGERS }, title: 'Rapports',
        loadComponent: () => import('./pages/reports').then((m) => m.Reports) },
    ],
  },
  { path: '**', redirectTo: '' },
];
