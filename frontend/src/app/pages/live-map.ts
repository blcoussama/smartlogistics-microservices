import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { LiveService } from '../core/live.service';
import { LiveView, Trip } from '../core/models';
import { MapLine, MapMarker, MapView } from '../shared/map-view';

@Component({
  selector: 'app-live-map',
  imports: [MapView, DecimalPipe, DatePipe, RouterLink],
  template: `
    <header class="page-head"><div><h1>Carte en direct</h1>
      <p class="muted">GPS des véhicules (MQTT → Kafka → Kafka Streams), poussé en WebSocket ·
        <span [class]="liveService.connected() ? 'dot on' : 'dot'"></span>{{ liveService.connected() ? 'connecté' : 'connexion…' }}</p></div></header>
    <div class="card"><app-map [markers]="markers()" [lines]="lines()" height="520px" /></div>
    <div class="card">
      <h3>Véhicules en route et simulateur GPS</h3>
      <table class="table">
        <thead><tr><th>Expédition</th><th>Trajet</th><th>Progression</th><th>Vitesse</th><th>Reste</th><th>Arrivée estimée</th><th>Simulation</th></tr></thead>
        <tbody>
          @for (t of rows(); track t.shipmentId) {
            <tr [class.late]="t.live?.delayRisk">
              <td><a [routerLink]="['/shipments', t.shipmentId]">{{ t.trackingNumber }}</a></td>
              <td>{{ t.route }}</td>
              <td><div class="bar"><div [style.width.%]="t.progressPct"></div></div> {{ t.progressPct }} %</td>
              <td>{{ t.paused ? 'à l\\'arrêt' : (t.speedKmh | number:'1.0-0') + ' km/h' }}</td>
              <td>{{ t.live ? (t.live.remainingKm | number:'1.0-0') + ' km' : '—' }}</td>
              <td>{{ t.live ? (t.live.estimatedArrival | date:'dd/MM HH:mm') : '—' }}
                @if (t.live?.delayRisk) { <span class="badge s-late">+{{ t.live!.delayMinutes }} min</span> }</td>
              <td class="sim">
                <button class="ghost small" (click)="speed(t, 15)" title="Simuler un bouchon">Bouchon</button>
                <button class="ghost small" (click)="speed(t, 85)">Normal</button>
                <button class="ghost small" (click)="pause(t)">{{ t.paused ? 'Repartir' : 'Arrêt' }}</button>
              </td>
            </tr>
          } @empty { <tr><td colspan="7" class="muted center">Aucun véhicule en route. Passez une expédition « En route » pour démarrer sa simulation.</td></tr> }
        </tbody>
      </table>
    </div>
  `,
  styles: [`
    .dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; background: #f59e0b; margin: 0 6px 1px 4px; } .dot.on { background: #10b981; }
    .bar { display: inline-block; width: 90px; height: 7px; background: var(--line); border-radius: 4px; vertical-align: middle; overflow: hidden; }
    .bar div { height: 100%; background: var(--brand); } .sim { white-space: nowrap; }
  `],
})
export class LiveMap implements OnInit, OnDestroy {
  private readonly api = inject(ApiService);
  protected readonly liveService = inject(LiveService);
  protected readonly auth = inject(AuthService);
  private unsubscribe?: () => void;
  private timer?: ReturnType<typeof setInterval>;

  protected readonly liveMap = signal(new Map<number, LiveView>());
  protected readonly trips = signal<Trip[]>([]);
  protected readonly rows = computed(() => this.trips().map((t) => ({ ...t, live: this.liveMap().get(t.shipmentId) })));
  protected readonly markers = computed<MapMarker[]>(() => [...this.liveMap().values()].flatMap((l) => [
    { id: l.shipmentId, lat: l.lat, lng: l.lng, color: l.delayRisk ? '#ef4444' : '#1f6feb', radius: 10,
      label: `${l.trackingNumber} · véhicule #${l.vehicleId} · ${l.speedKmh.toFixed(0)} km/h · ETA ${new Date(l.estimatedArrival).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' })}` },
    { id: 'd' + l.shipmentId, lat: l.destinationLat, lng: l.destinationLng, color: '#10b981', radius: 6, label: 'Destination : ' + l.destinationCity },
  ]));
  protected readonly lines = computed<MapLine[]>(() => [...this.liveMap().values()].map((l) => ({
    points: [[l.lat, l.lng], [l.destinationLat, l.destinationLng]] as [number, number][], color: l.delayRisk ? '#ef4444' : '#94a3b8', dashed: true,
  })));

  ngOnInit(): void {
    this.api.live().subscribe((list) => this.liveMap.set(new Map(list.map((l) => [l.shipmentId, l]))));
    this.loadTrips();
    this.timer = setInterval(() => this.loadTrips(), 4000);
    this.unsubscribe = this.liveService.subscribe('/topic/live', (l) => {
      const next = new Map(this.liveMap());
      next.set(l.shipmentId, l);
      this.liveMap.set(next);
    });
  }

  private loadTrips(): void {
    this.api.trips().subscribe({ next: (t) => this.trips.set(t), error: () => {} });
  }

  protected speed(t: Trip, kmh: number): void { this.api.setSpeed(t.shipmentId, kmh).subscribe(() => this.loadTrips()); }
  protected pause(t: Trip): void { this.api.togglePause(t.shipmentId).subscribe(() => this.loadTrips()); }

  ngOnDestroy(): void {
    this.unsubscribe?.();
    clearInterval(this.timer);
  }
}
