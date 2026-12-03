import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Page, STATUS_LABELS, Shipment } from '../core/models';
import { StatusBadge } from '../shared/status-badge';

@Component({
  selector: 'app-shipments-list',
  imports: [FormsModule, RouterLink, StatusBadge, DatePipe, CurrencyPipe, DecimalPipe],
  template: `
    <header class="page-head">
      <div><h1>{{ auth.hasAny('DRIVER') && !auth.isManager() ? 'Mes livraisons' : 'Expéditions' }}</h1>
        <p class="muted">{{ page()?.totalElements ?? 0 }} expédition(s)</p></div>
      @if (auth.hasAny('ADMIN', 'DISPATCHER', 'CLIENT')) { <a routerLink="/shipments/new" class="btn">+ Nouvelle expédition</a> }
    </header>
    <div class="card filters">
      <input placeholder="N° de suivi…" [(ngModel)]="q" (keyup.enter)="load(0)" />
      <select [(ngModel)]="status" (change)="load(0)">
        <option value="">Tous les statuts</option>
        @for (s of statuses; track s[0]) { <option [value]="s[0]">{{ s[1] }}</option> }
      </select>
      <label class="check"><input type="checkbox" [(ngModel)]="delayedOnly" (change)="load(0)" /> En retard seulement</label>
      <button class="ghost" (click)="load(0)">Rechercher</button>
    </div>
    <div class="card">
      <table class="table">
        <thead><tr><th>N° de suivi</th><th>Client</th><th>Trajet</th><th>Poids</th><th>Service</th><th>Statut</th><th>Livraison prévue</th><th>Prix TTC</th></tr></thead>
        <tbody>
          @for (s of page()?.content ?? []; track s.id) {
            <tr class="clickable" [routerLink]="['/shipments', s.id]">
              <td><strong>{{ s.trackingNumber }}</strong></td>
              <td>{{ s.clientName }}</td>
              <td>{{ s.origin.label }} → {{ s.destination.label }} <small class="muted">{{ s.distanceKm | number:'1.0-0' }} km</small></td>
              <td>{{ s.weightKg | number:'1.0-1' }} kg</td>
              <td>{{ s.serviceLevel === 'EXPRESS' ? 'Express' : 'Standard' }}</td>
              <td><app-status [status]="s.status" [delayed]="s.delayed" /></td>
              <td>{{ s.plannedDeliveryAt | date:'dd/MM/yyyy HH:mm' }}</td>
              <td>{{ s.priceTtc | currency:'MAD':'symbol':'1.2-2' }}</td>
            </tr>
          } @empty { <tr><td colspan="8" class="muted center">Aucune expédition.</td></tr> }
        </tbody>
      </table>
      @if ((page()?.totalPages ?? 0) > 1) {
        <div class="pager">
          <button class="ghost" [disabled]="pageIndex === 0" (click)="load(pageIndex - 1)">← Précédent</button>
          <span>Page {{ pageIndex + 1 }} / {{ page()?.totalPages }}</span>
          <button class="ghost" [disabled]="pageIndex + 1 >= (page()?.totalPages ?? 1)" (click)="load(pageIndex + 1)">Suivant →</button>
        </div>
      }
    </div>
  `,
  styles: [`.filters { display: flex; gap: 12px; align-items: center; flex-wrap: wrap; } .filters input:not([type]) { width: 220px; }`],
})
export class ShipmentsList implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly auth = inject(AuthService);
  protected readonly page = signal<Page<Shipment> | null>(null);
  protected readonly statuses = Object.entries(STATUS_LABELS);
  protected q = '';
  protected status = '';
  protected delayedOnly = false;
  protected pageIndex = 0;

  ngOnInit(): void {
    this.load(0);
  }

  load(index: number): void {
    this.pageIndex = index;
    this.api.shipments({ q: this.q, status: this.status, delayed: this.delayedOnly ? true : null, page: index, size: 15 })
      .subscribe((p) => this.page.set(p));
  }
}
