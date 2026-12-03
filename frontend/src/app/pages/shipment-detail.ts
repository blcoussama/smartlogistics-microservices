import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage, saveBlob } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { LiveService } from '../core/live.service';
import { Driver, Invoice, LiveView, STATUS_LABELS, Shipment, ShipmentStatus, Vehicle } from '../core/models';
import { MapLine, MapMarker, MapView } from '../shared/map-view';
import { StatusBadge } from '../shared/status-badge';

const NEXT: Partial<Record<ShipmentStatus, ShipmentStatus>> = { ASSIGNED: 'PICKED_UP', PICKED_UP: 'IN_TRANSIT', IN_TRANSIT: 'DELIVERED' };
const ACTION_LABELS: Partial<Record<ShipmentStatus, string>> = { PICKED_UP: 'Colis enlevé', IN_TRANSIT: 'Départ (en route)', DELIVERED: 'Livré' };

@Component({
  selector: 'app-shipment-detail',
  imports: [FormsModule, RouterLink, StatusBadge, MapView, DatePipe, CurrencyPipe, DecimalPipe],
  template: `
    @if (s(); as s) {
      <header class="page-head">
        <div><a routerLink="/shipments" class="back">← Expéditions</a>
          <h1>{{ s.trackingNumber }} <app-status [status]="s.status" [delayed]="s.delayed" /></h1>
          <p class="muted">{{ s.origin.label }} → {{ s.destination.label }} · {{ s.distanceKm | number:'1.0-0' }} km · {{ s.weightKg | number:'1.0-1' }} kg · {{ s.serviceLevel === 'EXPRESS' ? 'Express' : 'Standard' }}</p></div>
        <div class="actions">
          @if (next() && canAdvance()) { <button (click)="advance()">{{ actionLabel() }}</button> }
          @if (canCancel()) { <button class="danger" (click)="change('CANCELLED')">Annuler</button> }
          @if (invoice()) { <button class="ghost" (click)="downloadInvoice()">Facture {{ invoice()!.number }} (PDF)</button> }
        </div>
      </header>
      @if (error()) { <p class="error">{{ error() }}</p> }

      <div class="grid-3-1">
        <div class="card">
          <div class="card-head"><h3>Suivi</h3>
            @if (onRoad() && live(); as l) { <span class="muted">Dernière position {{ l.timestamp | date:'HH:mm:ss' }} · {{ l.speedKmh | number:'1.0-0' }} km/h</span> }</div>
          <app-map [markers]="markers()" [lines]="lines()" height="420px" />
          @if (onRoad() && live(); as l) {
            <div class="eta" [class.late]="l.delayRisk">
              <div><span>Distance restante</span><strong>{{ l.remainingKm | number:'1.0-0' }} km</strong></div>
              <div><span>Arrivée estimée</span><strong>{{ l.estimatedArrival | date:'dd/MM HH:mm' }}</strong></div>
              <div><span>Livraison prévue</span><strong>{{ l.plannedDeliveryAt | date:'dd/MM HH:mm' }}</strong></div>
              <div><span>{{ l.delayRisk ? 'Retard estimé' : 'Ponctualité' }}</span><strong>{{ l.delayRisk ? '+' + l.delayMinutes + ' min' : 'À l\\'heure' }}</strong></div>
            </div>
          } @else if (onRoad()) { <p class="muted">En attente de la première position GPS…</p> }
          @else if (s.status === 'DELIVERED') { <p class="muted">Livrée le {{ s.deliveredAt | date:'dd/MM/yyyy à HH:mm' }} — trajet parcouru en bleu.</p> }
        </div>
        <div class="side">
          <div class="card info">
            <h3>Détails</h3>
            <div><span>Client</span><strong>{{ s.clientName }}@if (!s.clientVerified) { <small class="warn-text"> (non vérifié)</small> }</strong></div>
            <div><span>Marchandise</span><strong>{{ s.description || '—' }}</strong></div>
            <div><span>Livraison prévue</span><strong>{{ s.plannedDeliveryAt | date:'dd/MM/yyyy HH:mm' }}</strong></div>
            @if (s.deliveredAt) { <div><span>Livrée le</span><strong>{{ s.deliveredAt | date:'dd/MM/yyyy HH:mm' }}</strong></div> }
            <div><span>Prix TTC</span><strong>{{ s.priceTtc | currency:'MAD':'symbol':'1.2-2' }}</strong></div>
            <div><span>Tarification</span><strong>{{ s.pricingSource === 'GRPC' ? 'gRPC (billing)' : 'Estimation locale' }}</strong></div>
            <div><span>Véhicule / chauffeur</span><strong>{{ s.vehicleId ? '#' + s.vehicleId + ' / #' + s.driverId : '—' }}</strong></div>
          </div>
          @if (auth.isManager() && (s.status === 'CREATED' || s.status === 'ASSIGNED')) {
            <div class="card form">
              <h3>{{ s.status === 'CREATED' ? 'Affecter' : 'Réaffecter' }}</h3>
              <label>Véhicule disponible (capacité ≥ {{ s.weightKg | number:'1.0-0' }} kg)
                <select [(ngModel)]="vehicleId">
                  @for (v of vehicles(); track v.id) { <option [ngValue]="v.id">{{ v.plateNumber }} — {{ v.model }} ({{ v.capacityKg | number:'1.0-0' }} kg, {{ v.homeCity }})</option> }
                </select></label>
              <label>Chauffeur disponible
                <select [(ngModel)]="driverId">
                  @for (d of drivers(); track d.id) { <option [ngValue]="d.id">{{ d.fullName }}</option> }
                </select></label>
              <button (click)="assign()" [disabled]="!vehicleId || !driverId">Affecter</button>
            </div>
          }
          <div class="card">
            <h3>Historique</h3>
            <ol class="timeline">
              @for (h of s.history; track $index) {
                <li><strong>{{ label(h.status) }}</strong> <small class="muted">{{ h.occurredAt | date:'dd/MM HH:mm:ss' }} · {{ h.changedBy }}</small>
                  @if (h.comment) { <p>{{ h.comment }}</p> }</li>
              }
            </ol>
          </div>
        </div>
      </div>
    } @else if (error()) { <p class="error">{{ error() }}</p> } @else { <p class="muted">Chargement…</p> }
  `,
  styles: [`
    .card-head { display: flex; justify-content: space-between; align-items: baseline; }
    .eta { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; margin-top: 14px; }
    .eta div { background: var(--soft); border-radius: 10px; padding: 10px 12px; } .eta span { display: block; font-size: 12px; color: var(--muted); }
    .eta.late div { background: #fff1f0; } .eta strong { font-size: 17px; }
    .side { display: flex; flex-direction: column; gap: 18px; } .side .card { margin: 0; }
    .info div { display: flex; justify-content: space-between; gap: 10px; padding: 7px 0; border-bottom: 1px solid var(--line); font-size: 14px; }
    .info span { color: var(--muted); } .info strong { text-align: right; }
    .timeline { list-style: none; padding: 0; margin: 0; border-left: 2px solid var(--line); }
    .timeline li { padding: 0 0 12px 14px; position: relative; font-size: 14px; }
    .timeline li::before { content: ''; position: absolute; left: -6px; top: 5px; width: 10px; height: 10px; border-radius: 50%; background: var(--brand); }
    .timeline small { margin-left: 6px; } .timeline p { margin: 2px 0 0; color: var(--muted); font-size: 13px; }
    .warn-text { color: #b45309; }
  `],
})
export class ShipmentDetail implements OnInit, OnDestroy {
  readonly id = input.required<string>();
  private readonly api = inject(ApiService);
  private readonly liveService = inject(LiveService);
  protected readonly auth = inject(AuthService);
  private unsubscribe?: () => void;

  protected readonly s = signal<Shipment | null>(null);
  protected readonly live = signal<LiveView | null>(null);
  protected readonly track = signal<[number, number][]>([]);
  protected readonly vehicles = signal<Vehicle[]>([]);
  protected readonly drivers = signal<Driver[]>([]);
  protected readonly invoice = signal<Invoice | null>(null);
  protected readonly error = signal('');
  protected vehicleId: number | null = null;
  protected driverId: number | null = null;

  /** Le suivi en direct (position, ETA) n'a de sens que pendant le transport. */
  protected readonly onRoad = computed(() => { const st = this.s()?.status; return st === 'PICKED_UP' || st === 'IN_TRANSIT'; });
  protected readonly next = computed(() => { const s = this.s(); return s ? NEXT[s.status] : undefined; });
  protected readonly actionLabel = computed(() => ACTION_LABELS[this.next()!] ?? '');
  protected readonly canAdvance = computed(() => this.auth.isManager() || this.auth.hasAny('DRIVER'));
  protected readonly canCancel = computed(() => {
    const s = this.s();
    return !!s && (s.status === 'CREATED' || s.status === 'ASSIGNED') && this.auth.hasAny('ADMIN', 'DISPATCHER', 'CLIENT');
  });
  protected readonly markers = computed<MapMarker[]>(() => {
    const s = this.s();
    if (!s) return [];
    const m: MapMarker[] = [
      { id: 'o', lat: s.origin.lat, lng: s.origin.lng, label: 'Départ : ' + s.origin.label, color: '#64748b', radius: 7 },
      { id: 'd', lat: s.destination.lat, lng: s.destination.lng, label: 'Arrivée : ' + s.destination.label, color: '#10b981', radius: 8 },
    ];
    const l = this.live();
    if (l && this.onRoad()) m.push({ id: 'v', lat: l.lat, lng: l.lng, label: `Véhicule #${l.vehicleId} · ${l.speedKmh.toFixed(0)} km/h`, color: l.delayRisk ? '#ef4444' : '#1f6feb', radius: 11 });
    return m;
  });
  protected readonly lines = computed<MapLine[]>(() => {
    const s = this.s();
    if (!s) return [];
    return [
      { points: [[s.origin.lat, s.origin.lng], [s.destination.lat, s.destination.lng]], color: '#94a3b8', dashed: true },
      ...(this.track().length > 1 ? [{ points: this.track(), color: '#1f6feb' }] : []),
    ];
  });

  ngOnInit(): void {
    this.reload();
    this.api.positions(+this.id()).subscribe({ next: (p) => this.track.set(p.map((x) => [x.lat, x.lng])), error: () => {} });
    this.api.shipmentLive(+this.id()).subscribe({ next: (l) => this.live.set(l), error: () => {} });
    this.unsubscribe = this.liveService.subscribe(`/topic/shipments/${this.id()}`, (l) => {
      this.live.set(l);
      this.track.set([...this.track(), [l.lat, l.lng]]);
      if (l.delayRisk && !this.s()?.delayed) this.reload();
    });
  }

  private reload(): void {
    this.api.shipment(+this.id()).subscribe({
      next: (s) => {
        this.s.set(s);
        if (this.auth.isManager() && (s.status === 'CREATED' || s.status === 'ASSIGNED')) this.loadFleet(s);
        if (s.status === 'DELIVERED' && this.auth.hasAny('ADMIN', 'DISPATCHER', 'CLIENT')) {
          this.api.invoices().subscribe((p) => this.invoice.set(p.content.find((i) => i.shipmentId === s.id) ?? null));
        }
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private loadFleet(s: Shipment): void {
    this.api.vehicles('AVAILABLE').subscribe((v) => {
      const ok = v.filter((x) => x.capacityKg >= s.weightKg).sort((a, b) => a.capacityKg - b.capacityKg);
      this.vehicles.set(ok);
      this.vehicleId = s.vehicleId ?? ok[0]?.id ?? null;
    });
    this.api.drivers('AVAILABLE').subscribe((d) => { this.drivers.set(d); this.driverId = s.driverId ?? d[0]?.id ?? null; });
  }

  protected label(st: ShipmentStatus): string { return STATUS_LABELS[st]; }

  protected assign(): void {
    this.error.set('');
    this.api.assign(+this.id(), this.vehicleId!, this.driverId!).subscribe({ next: (s) => this.s.set(s), error: (e) => this.error.set(errorMessage(e)) });
  }

  protected advance(): void { this.change(this.next()!); }

  protected change(status: ShipmentStatus): void {
    this.error.set('');
    this.api.changeStatus(+this.id(), status).subscribe({ next: () => this.reload(), error: (e) => this.error.set(errorMessage(e)) });
  }

  protected downloadInvoice(): void {
    const i = this.invoice()!;
    this.api.invoicePdf(i.id).subscribe((b) => saveBlob(b, `${i.number}.pdf`));
  }

  ngOnDestroy(): void { this.unsubscribe?.(); }
}
