import { DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { Driver, Vehicle } from '../core/models';

const V_STATUS: Record<string, string> = { AVAILABLE: 'Disponible', ON_MISSION: 'En mission', MAINTENANCE: 'Maintenance', OFF_DUTY: 'Repos' };
const V_TYPE: Record<string, string> = { VAN: 'Fourgon', TRUCK: 'Camion', SEMI_TRAILER: 'Semi-remorque' };

@Component({
  selector: 'app-fleet',
  imports: [DecimalPipe, RouterLink],
  template: `
    <header class="page-head"><div><h1>Flotte</h1><p class="muted">Véhicules et chauffeurs, mis à jour par les événements Kafka des expéditions</p></div></header>
    <div class="grid-2">
      <div class="card"><h3>Véhicules ({{ vehicles().length }})</h3>
        <table class="table compact">
          <thead><tr><th>Immatriculation</th><th>Type</th><th>Modèle</th><th>Capacité</th><th>Base</th><th>Statut</th></tr></thead>
          <tbody>@for (v of vehicles(); track v.id) {
            <tr><td><strong>{{ v.plateNumber }}</strong></td><td>{{ type(v.type) }}</td><td>{{ v.model }}</td>
              <td>{{ v.capacityKg | number:'1.0-0' }} kg</td><td>{{ v.homeCity }}</td>
              <td><span class="badge f-{{ v.status }}">{{ status(v.status) }}</span>
                @if (v.currentShipmentId) { <a [routerLink]="['/shipments', v.currentShipmentId]"> #{{ v.currentShipmentId }}</a> }</td></tr>
          }</tbody>
        </table></div>
      <div class="card"><h3>Chauffeurs ({{ drivers().length }})</h3>
        <table class="table compact">
          <thead><tr><th>Nom</th><th>Permis</th><th>Téléphone</th><th>Statut</th></tr></thead>
          <tbody>@for (d of drivers(); track d.id) {
            <tr><td><strong>{{ d.fullName }}</strong></td><td>{{ d.licenseNumber }}</td><td>{{ d.phone }}</td>
              <td><span class="badge f-{{ d.status }}">{{ status(d.status) }}</span>
                @if (d.currentShipmentId) { <a [routerLink]="['/shipments', d.currentShipmentId]"> #{{ d.currentShipmentId }}</a> }</td></tr>
          }</tbody>
        </table></div>
    </div>
  `,
})
export class Fleet implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly drivers = signal<Driver[]>([]);
  ngOnInit(): void {
    this.api.vehicles().subscribe((v) => this.vehicles.set(v));
    this.api.drivers().subscribe((d) => this.drivers.set(d));
  }
  protected status(s: string): string { return V_STATUS[s] ?? s; }
  protected type(t: string): string { return V_TYPE[t] ?? t; }
}
