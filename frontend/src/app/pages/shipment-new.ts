import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, ValidatorFn, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, errorMessage } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { City, Client, Quote } from '../core/models';
import { FieldError } from '../shared/field-error';

/** Validateur de groupe : villes de départ et d'arrivée différentes. */
const differentCities: ValidatorFn = (g: AbstractControl): ValidationErrors | null =>
  g.get('originCity')?.value && g.get('originCity')?.value === g.get('destinationCity')?.value ? { sameCity: true } : null;

/** Validateur de champ : date facultative, mais dans le futur si elle est renseignée. */
const futureOrEmpty: ValidatorFn = (c: AbstractControl): ValidationErrors | null =>
  c.value && new Date(c.value).getTime() <= Date.now() ? { future: true } : null;

@Component({
  selector: 'app-shipment-new',
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe, DecimalPipe, DatePipe, FieldError],
  template: `
    <header class="page-head"><div><a routerLink="/shipments" class="back">← Expéditions</a><h1>Nouvelle expédition</h1></div></header>
    <div class="grid-2">
      <form class="card form" [formGroup]="form" (ngSubmit)="create()">
        @if (auth.isManager()) {
          <label>Client
            <select formControlName="clientId">
              <option [ngValue]="null" disabled>Choisir un client…</option>
              @for (c of clients(); track c.id) { <option [ngValue]="c.id">{{ c.code }} — {{ c.companyName }} ({{ c.city }})</option> }
            </select><app-field-error [control]="form.controls.clientId" /></label>
        } @else {
          <p class="muted">Expédition au nom de <strong>{{ myCompany() }}</strong></p>
        }
        <div class="row">
          <label>Départ<select formControlName="originCity">
            @for (c of cities(); track c.code) { <option [value]="c.code">{{ c.label }}</option> }</select></label>
          <label>Arrivée<select formControlName="destinationCity">
            @for (c of cities(); track c.code) { <option [value]="c.code">{{ c.label }}</option> }</select></label>
        </div>
        @if (form.errors?.['sameCity']) { <small class="field-error">Le départ et l'arrivée doivent être différents</small> }
        <div class="row">
          <label>Poids (kg)<input type="number" step="0.1" formControlName="weightKg" /><app-field-error [control]="form.controls.weightKg" /></label>
          <label>Service<select formControlName="serviceLevel">
            <option value="STANDARD">Standard (J+1)</option><option value="EXPRESS">Express (+45 %)</option></select></label>
        </div>
        <label>Description de la marchandise<input formControlName="description" placeholder="ex. 12 palettes de carreaux" />
          <app-field-error [control]="form.controls.description" /></label>
        <label>Livraison souhaitée (facultatif)<input type="datetime-local" formControlName="requestedDeliveryAt" />
          <app-field-error [control]="form.controls.requestedDeliveryAt" /></label>
        @if (error()) { <p class="error">{{ error() }}</p> }
        <div class="actions">
          <button type="button" class="ghost" (click)="computeQuote()" [disabled]="routeInvalid()">Calculer le prix</button>
          <button type="submit" [disabled]="form.invalid || busy()">Créer l'expédition</button>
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
    .quote .total strong { font-size: 20px; color: var(--brand); } .small { font-size: 12px; margin-top: 12px; }
    .field-error { color: #b91c1c; font-weight: 500; font-size: 12px; }`],
})
export class ShipmentNew implements OnInit {
  private readonly api = inject(ApiService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder);
  protected readonly auth = inject(AuthService);
  protected readonly cities = signal<City[]>([]);
  protected readonly clients = signal<Client[]>([]);
  protected readonly myCompany = signal('');
  protected readonly quote = signal<Quote | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected readonly form = this.fb.group({
    clientId: this.fb.control<number | null>(null, this.auth.isManager() ? Validators.required : []),
    originCity: this.fb.nonNullable.control('TANGER', Validators.required),
    destinationCity: this.fb.nonNullable.control('CASABLANCA', Validators.required),
    weightKg: this.fb.nonNullable.control(250, [Validators.required, Validators.min(0.1), Validators.max(25000)]),
    serviceLevel: this.fb.nonNullable.control<'STANDARD' | 'EXPRESS'>('STANDARD'),
    description: this.fb.nonNullable.control('', Validators.maxLength(255)),
    requestedDeliveryAt: this.fb.nonNullable.control('', futureOrEmpty),
  }, { validators: differentCities });

  ngOnInit(): void {
    this.api.cities().subscribe((c) => this.cities.set(c));
    if (this.auth.isManager()) this.api.clients().subscribe((p) => this.clients.set(p.content.filter((c) => c.active)));
    else this.api.myClient().subscribe((c) => this.myCompany.set(c.companyName));
    // Tout changement du trajet, du poids ou du service invalide le devis affiché.
    this.form.valueChanges.subscribe(() => this.quote.set(null));
  }

  protected routeInvalid(): boolean {
    const c = this.form.controls;
    return !!this.form.errors?.['sameCity'] || c.weightKg.invalid;
  }

  computeQuote(): void {
    this.error.set('');
    const v = this.form.getRawValue();
    this.api.quote({ originCity: v.originCity, destinationCity: v.destinationCity, weightKg: v.weightKg, serviceLevel: v.serviceLevel })
      .subscribe({ next: (q) => this.quote.set(q), error: (e) => this.error.set(errorMessage(e)) });
  }

  create(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.error.set('');
    this.busy.set(true);
    const v = this.form.getRawValue();
    this.api.createShipment({ ...v, description: v.description || null,
      requestedDeliveryAt: v.requestedDeliveryAt ? new Date(v.requestedDeliveryAt).toISOString() : null }).subscribe({
      next: (s) => this.router.navigate(['/shipments', s.id]),
      error: (e) => { this.error.set(errorMessage(e)); this.busy.set(false); },
    });
  }
}
