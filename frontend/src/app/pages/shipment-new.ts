import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { City, Client, Quote } from '../core/models';

@Component({
  selector: 'app-shipment-new',
  imports: [FormsModule, RouterLink, CurrencyPipe, DecimalPipe, DatePipe],
  template: `
    <header class="page-head"><div><a routerLink="/shipments" class="back">← Expéditions</a><h1>Nouvelle expédition</h1></div></header>
    <div class="grid-2">
      <form class="card form" (ngSubmit)="create()">
        @if (auth.isManager()) {
          <label>Client
            <select name="clientId" [(ngModel)]="form.clientId" required>
              <option [ngValue]="null" disabled>Choisir un client…</option>
              @for (c of clients(); track c.id) { <option [ngValue]="c.id">{{ c.code }} — {{ c.companyName }} ({{ c.city }})</option> }
            </select></label>
        } @else {
          <p class="muted">Expédition au nom de <strong>{{ myCompany() }}</strong></p>
        }
        <div class="row">
          <label>Départ<select name="origin" [(ngModel)]="form.originCity" (change)="quote.set(null)" required>
            @for (c of cities(); track c.code) { <option [value]="c.code">{{ c.label }}</option> }</select></label>
          <label>Arrivée<select name="destination" [(ngModel)]="form.destinationCity" (change)="quote.set(null)" required>
            @for (c of cities(); track c.code) { <option [value]="c.code">{{ c.label }}</option> }</select></label>
        </div>
        <div class="row">
          <label>Poids (kg)<input name="weight" type="number" min="0.1" step="0.1" [(ngModel)]="form.weightKg" (change)="quote.set(null)" required /></label>
          <label>Service<select name="level" [(ngModel)]="form.serviceLevel" (change)="quote.set(null)">
            <option value="STANDARD">Standard (J+1)</option><option value="EXPRESS">Express (+45 %)</option></select></label>
        </div>
        <label>Description de la marchandise<input name="description" maxlength="255" [(ngModel)]="form.description" placeholder="ex. 12 palettes de carreaux" /></label>
        <label>Livraison souhaitée (facultatif)<input name="due" type="datetime-local" [(ngModel)]="form.requestedDeliveryAt" /></label>
        @if (error()) { <p class="error">{{ error() }}</p> }
        <div class="actions">
          <button type="button" class="ghost" (click)="computeQuote()">Calculer le prix</button>
          <button type="submit" [disabled]="busy()">Créer l'expédition</button>
        </div>
      </form>
      <div class="card">
        <h3>Devis</h3>
        @if (quote(); as q) {
          <div class="quote">
            <div><span>Trajet</span><strong>{{ q.originCity }} → {{ q.destinationCity }}</strong></div>
            <div><span>Distance routière estimée</span><strong>{{ q.distanceKm | number:'1.0-1' }} km</strong></div>
            <div><span>Total HT</span><strong>{{ q.totalHt | currency:'MAD':'symbol':'1.2-2' }}</strong></div>
            <div><span>TVA (20 %)</span><strong>{{ q.tva | currency:'MAD':'symbol':'1.2-2' }}</strong></div>
            <div class="total"><span>Total TTC</span><strong>{{ q.totalTtc | currency:'MAD':'symbol':'1.2-2' }}</strong></div>
            <div><span>Livraison estimée</span><strong>{{ q.estimatedDeliveryAt | date:'EEEE dd/MM à HH:mm' }}</strong></div>
          </div>
          <p class="muted small">Tarif {{ q.tariffVersion }} · {{ q.source === 'GRPC' ? 'calculé par le moteur de tarification (gRPC, billing-service)' : 'estimation provisoire (moteur de tarification indisponible)' }}</p>
        } @else { <p class="muted">Renseignez le trajet et le poids, puis « Calculer le prix ».</p> }
      </div>
    </div>
  `,
  styles: [`.quote div { display: flex; justify-content: space-between; padding: 8px 0; border-bottom: 1px solid var(--line); }
    .quote .total strong { font-size: 20px; color: var(--brand); } .small { font-size: 12px; margin-top: 12px; }`],
})
export class ShipmentNew implements OnInit {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);
  protected readonly cities = signal<City[]>([]);
  protected readonly clients = signal<Client[]>([]);
  protected readonly myCompany = signal('');
  protected readonly quote = signal<Quote | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  protected form = { clientId: null as number | null, originCity: 'TANGER', destinationCity: 'CASABLANCA', weightKg: 250,
    serviceLevel: 'STANDARD', description: '', requestedDeliveryAt: '' };

  ngOnInit(): void {
    this.api.cities().subscribe((c) => this.cities.set(c));
    if (this.auth.isManager()) this.api.clients().subscribe((p) => this.clients.set(p.content.filter((c) => c.active)));
    else this.api.myClient().subscribe((c) => this.myCompany.set(c.companyName));
  }

  computeQuote(): void {
    this.error.set('');
    this.api.quote({ originCity: this.form.originCity, destinationCity: this.form.destinationCity, weightKg: this.form.weightKg,
      serviceLevel: this.form.serviceLevel }).subscribe({ next: (q) => this.quote.set(q), error: (e) => this.error.set(errorMessage(e)) });
  }

  create(): void {
    this.error.set('');
    this.busy.set(true);
    const body = { ...this.form, requestedDeliveryAt: this.form.requestedDeliveryAt ? new Date(this.form.requestedDeliveryAt).toISOString() : null };
    this.api.createShipment(body).subscribe({
      next: (s) => this.router.navigate(['/shipments', s.id]),
      error: (e) => { this.error.set(errorMessage(e)); this.busy.set(false); },
    });
  }
}
