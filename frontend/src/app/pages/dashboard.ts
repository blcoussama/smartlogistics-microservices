import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ChartConfiguration } from 'chart.js';
import { BaseChartDirective } from 'ng2-charts';
import { ApiService } from '../core/api.service';
import { LiveService } from '../core/live.service';
import { BillingStats, LiveView, STATUS_LABELS, ShipmentStats, ShipmentStatus } from '../core/models';
import { MapMarker, MapView } from '../shared/map-view';

const STATUS_COLORS: Record<ShipmentStatus, string> = {
  CREATED: '#94a3b8', ASSIGNED: '#6366f1', PICKED_UP: '#0ea5e9', IN_TRANSIT: '#f59e0b', DELIVERED: '#10b981', CANCELLED: '#ef4444',
};

@Component({
  selector: 'app-dashboard',
  imports: [BaseChartDirective, MapView, DecimalPipe, CurrencyPipe, DatePipe, RouterLink],
  template: `
    <header class="page-head"><div><h1>Tableau de bord</h1><p class="muted">Activité en temps réel de la plateforme</p></div>
      <a routerLink="/shipments/new" class="btn">+ Nouvelle expédition</a></header>

    <section class="kpis">
      <div class="kpi"><span>Expéditions</span><strong>{{ stats()?.total ?? '—' }}</strong><small>au total</small></div>
      <div class="kpi"><span>En route</span><strong>{{ live().length }}</strong><small>positions GPS en direct</small></div>
      <div class="kpi warn"><span>Risques de retard</span><strong>{{ lateCount() }}</strong><small>détectés par Kafka Streams</small></div>
      <div class="kpi ok"><span>Chiffre d'affaires livré</span><strong>{{ (stats()?.deliveredRevenue ?? 0) | currency:'MAD':'symbol':'1.0-0' }}</strong><small>TTC</small></div>
      <div class="kpi"><span>Encours clients</span><strong>{{ (billing()?.outstandingTtc ?? 0) | currency:'MAD':'symbol':'1.0-0' }}</strong><small>{{ billing()?.issued ?? 0 }} facture(s) à régler</small></div>
    </section>

    <section class="grid-2">
      <div class="card"><h3>Expéditions créées — 7 derniers jours</h3>
        <canvas baseChart [data]="daysChart()" [options]="barOptions" type="bar"></canvas></div>
      <div class="card"><h3>Répartition par statut</h3>
        <div class="doughnut"><canvas baseChart [data]="statusChart()" [options]="doughnutOptions" type="doughnut"></canvas></div></div>
    </section>

    <section class="grid-2">
      <div class="card"><div class="card-head"><h3>Véhicules en route</h3><a routerLink="/live">Carte complète →</a></div>
        <app-map [markers]="markers()" height="320px" />
      </div>
      <div class="card"><h3>Suivi des livraisons en cours</h3>
        @if (live().length === 0) { <p class="muted">Aucun véhicule en route pour le moment.</p> }
        <table class="table compact">
          <thead><tr><th>Expédition</th><th>Trajet</th><th>Reste</th><th>Arrivée estimée</th></tr></thead>
          <tbody>
            @for (l of live(); track l.shipmentId) {
              <tr [class.late]="l.delayRisk">
                <td><a [routerLink]="['/shipments', l.shipmentId]">{{ l.trackingNumber }}</a></td>
                <td>{{ l.originCity }} → {{ l.destinationCity }}</td>
                <td>{{ l.remainingKm | number:'1.0-0' }} km</td>
                <td>{{ l.estimatedArrival | date:'dd/MM HH:mm' }} @if (l.delayRisk) { <span class="badge s-late">+{{ l.delayMinutes }} min</span> }</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>

    <section class="card"><h3>Chiffre d'affaires facturé par mois (TTC)</h3>
      <canvas baseChart [data]="revenueChart()" [options]="barOptions" type="bar" height="80"></canvas></section>
  `,
  styles: [`.doughnut { max-width: 320px; margin: 0 auto; } .card-head { display: flex; justify-content: space-between; align-items: baseline; }`],
})
export class Dashboard implements OnInit, OnDestroy {
  private readonly api = inject(ApiService);
  private readonly liveService = inject(LiveService);
  private unsubscribe?: () => void;

  protected readonly stats = signal<ShipmentStats | null>(null);
  protected readonly billing = signal<BillingStats | null>(null);
  protected readonly liveMap = signal(new Map<number, LiveView>());
  protected readonly live = computed(() => [...this.liveMap().values()]);
  protected readonly lateCount = computed(() => Math.max(this.stats()?.delayed ?? 0, this.live().filter((l) => l.delayRisk).length));

  protected readonly markers = computed<MapMarker[]>(() => this.live().map((l) => ({
    id: l.shipmentId, lat: l.lat, lng: l.lng, color: l.delayRisk ? '#ef4444' : '#1f6feb',
    label: `${l.trackingNumber} · ${l.speedKmh.toFixed(0)} km/h · ${l.remainingKm.toFixed(0)} km restants`,
  })));

  protected readonly daysChart = computed<ChartConfiguration<'bar'>['data']>(() => ({
    labels: (this.stats()?.lastSevenDays ?? []).map((d) => d.day.slice(8, 10) + '/' + d.day.slice(5, 7)),
    datasets: [{ data: (this.stats()?.lastSevenDays ?? []).map((d) => d.count), label: 'Expéditions', backgroundColor: '#1f6feb', borderRadius: 6 }],
  }));
  protected readonly statusChart = computed<ChartConfiguration<'doughnut'>['data']>(() => {
    const entries = Object.entries(this.stats()?.byStatus ?? {}) as [ShipmentStatus, number][];
    return {
      labels: entries.map(([s]) => STATUS_LABELS[s]),
      datasets: [{ data: entries.map(([, n]) => n), backgroundColor: entries.map(([s]) => STATUS_COLORS[s]) }],
    };
  });
  protected readonly revenueChart = computed<ChartConfiguration<'bar'>['data']>(() => ({
    labels: (this.billing()?.revenueByMonth ?? []).map((m) => m.month),
    datasets: [{ data: (this.billing()?.revenueByMonth ?? []).map((m) => m.totalTtc), label: 'MAD TTC', backgroundColor: '#10b981', borderRadius: 6 }],
  }));
  protected readonly barOptions: ChartConfiguration<'bar'>['options'] = {
    responsive: true, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, ticks: { precision: 0 } } },
  };
  protected readonly doughnutOptions: ChartConfiguration<'doughnut'>['options'] = { plugins: { legend: { position: 'bottom' } } };

  ngOnInit(): void {
    this.api.shipmentStats().subscribe({ next: (s) => this.stats.set(s), error: () => {} });
    this.api.billingStats().subscribe({ next: (b) => this.billing.set(b), error: () => {} });
    this.api.live().subscribe({ next: (list) => this.liveMap.set(new Map(list.map((l) => [l.shipmentId, l]))), error: () => {} });
    this.unsubscribe = this.liveService.subscribe('/topic/live', (l) => {
      const next = new Map(this.liveMap());
      if (l.status === 'IN_TRANSIT' || l.status === 'PICKED_UP') next.set(l.shipmentId, l); else next.delete(l.shipmentId);
      this.liveMap.set(next);
    });
  }

  ngOnDestroy(): void {
    this.unsubscribe?.();
  }
}
