import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { ChartConfiguration } from 'chart.js';
import { BaseChartDirective } from 'ng2-charts';
import { ApiService, errorMessage, saveBlob } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { DailyReport, JobExecution } from '../core/models';

@Component({
  selector: 'app-reports',
  imports: [CurrencyPipe, DatePipe, DecimalPipe, BaseChartDirective],
  template: `
    <header class="page-head"><div><h1>Rapports</h1><p class="muted">Job Spring Batch quotidien (00:05) : CSV détaillé + indicateurs, calculés sur le modèle de lecture</p></div>
      @if (auth.hasAny('ADMIN')) { <button (click)="run()" [disabled]="running()">{{ running() ? 'Exécution…' : 'Générer le rapport du jour' }}</button> }</header>
    @if (error()) { <p class="error">{{ error() }}</p> }
    <div class="grid-2">
      <div class="card"><h3>Destinations les plus demandées</h3>
        <canvas baseChart [data]="destChart()" [options]="barOptions" type="bar"></canvas>
        <p class="muted">Durée moyenne de livraison : {{ overviewData()?.averageDeliveryHours ?? 0 }} h · CA livré : {{ (overviewData()?.revenueTtc ?? 0) | currency:'MAD':'symbol':'1.0-0' }}</p></div>
      <div class="card"><h3>Dernières exécutions du job</h3>
        <table class="table compact">
          <thead><tr><th>#</th><th>Jour</th><th>Statut</th><th>Lu / écrit</th><th>Durée</th></tr></thead>
          <tbody>@for (e of executions(); track e.id) {
            <tr><td>{{ e.id }}</td><td>{{ e.day }}</td><td><span class="badge" [class]="e.status === 'COMPLETED' ? 'badge f-AVAILABLE' : 'badge s-CANCELLED'">{{ e.status }}</span></td>
              <td>{{ e.steps[0]?.read }} / {{ e.steps[0]?.written }}</td><td>{{ e.durationMs }} ms</td></tr>
          }</tbody>
        </table></div>
    </div>
    <div class="card"><h3>Rapports quotidiens</h3>
      <table class="table">
        <thead><tr><th>Jour</th><th>Créées</th><th>Livrées</th><th>À l'heure</th><th>Signalées en retard</th><th>Annulées</th><th>CA livré TTC</th><th>Axes principaux</th><th></th></tr></thead>
        <tbody>@for (r of reports(); track r.day) {
          <tr><td><strong>{{ r.day | date:'EEE dd/MM/yyyy' }}</strong></td><td>{{ r.created }}</td><td>{{ r.delivered }}</td>
            <td>{{ r.onTimeRate === null ? '—' : (r.onTimeRate | number:'1.0-1') + ' %' }}</td><td>{{ r.delayed }}</td><td>{{ r.cancelled }}</td>
            <td>{{ r.revenueTtc | currency:'MAD':'symbol':'1.2-2' }}</td><td>{{ r.topRoutes }}</td>
            <td><button class="ghost small" (click)="csv(r)">CSV ({{ r.csvLines }})</button></td></tr>
        } @empty { <tr><td colspan="9" class="muted center">Aucun rapport généré.</td></tr> }</tbody>
      </table></div>
  `,
})
export class Reports implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly auth = inject(AuthService);
  protected readonly reports = signal<DailyReport[]>([]);
  protected readonly executions = signal<JobExecution[]>([]);
  protected readonly overviewData = signal<{ byDestination: { city: string; count: number }[]; revenueTtc: number; averageDeliveryHours: number } | null>(null);
  protected readonly running = signal(false);
  protected readonly error = signal('');
  protected readonly destChart = computed<ChartConfiguration<'bar'>['data']>(() => ({
    labels: (this.overviewData()?.byDestination ?? []).map((d) => d.city),
    datasets: [{ data: (this.overviewData()?.byDestination ?? []).map((d) => d.count), backgroundColor: '#6366f1', borderRadius: 6, label: 'Expéditions' }],
  }));
  protected readonly barOptions: ChartConfiguration<'bar'>['options'] = { indexAxis: 'y', plugins: { legend: { display: false } }, scales: { x: { beginAtZero: true, ticks: { precision: 0 } } } };

  ngOnInit(): void { this.load(); }
  private load(): void {
    this.api.reports().subscribe((r) => this.reports.set(r));
    this.api.executions().subscribe((e) => this.executions.set([...e].sort((a, b) => b.id - a.id).slice(0, 8)));
    this.api.overview().subscribe((o) => this.overviewData.set(o));
  }
  protected run(): void {
    this.running.set(true);
    this.api.runReport().subscribe({ next: () => { this.running.set(false); this.load(); }, error: (e) => { this.running.set(false); this.error.set(errorMessage(e)); } });
  }
  protected csv(r: DailyReport): void { this.api.reportCsv(r.day).subscribe((b) => saveBlob(b, `activite-${r.day}.csv`)); }
}
