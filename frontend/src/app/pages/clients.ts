import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Client } from '../core/models';
import { FieldError } from '../shared/field-error';

@Component({
  selector: 'app-clients',
  imports: [ReactiveFormsModule, FormsModule, DatePipe, FieldError],
  template: `
    <header class="page-head"><div><h1>Clients</h1><p class="muted">{{ clients().length }} client(s)</p></div>
      <button (click)="showForm.set(!showForm())">{{ showForm() ? 'Fermer' : '+ Nouveau client' }}</button></header>
    @if (showForm()) {
      <form class="card form grid-form" [formGroup]="form" (ngSubmit)="create()">
        <label>Raison sociale<input formControlName="companyName" /><app-field-error [control]="form.controls.companyName" /></label>
        <label>Contact<input formControlName="contactName" /><app-field-error [control]="form.controls.contactName" /></label>
        <label>E-mail<input type="email" formControlName="email" /><app-field-error [control]="form.controls.email" /></label>
        <label>Téléphone<input formControlName="phone" placeholder="+212 6…" /><app-field-error [control]="form.controls.phone" /></label>
        <label>Adresse<input formControlName="address" /><app-field-error [control]="form.controls.address" /></label>
        <label>Ville<input formControlName="city" /><app-field-error [control]="form.controls.city" /></label>
        @if (error()) { <p class="error full">{{ error() }}</p> }
        <div class="full"><button type="submit" [disabled]="form.invalid">Enregistrer</button></div>
      </form>
    }
    <div class="card filters"><input placeholder="Rechercher (nom, contact, ville, code)…" [(ngModel)]="q" (keyup.enter)="load()" />
      <button class="ghost" (click)="load()">Rechercher</button></div>
    <div class="card">
      <table class="table">
        <thead><tr><th>Code</th><th>Raison sociale</th><th>Contact</th><th>E-mail</th><th>Téléphone</th><th>Ville</th><th>Client depuis</th><th>Statut</th></tr></thead>
        <tbody>@for (c of clients(); track c.id) {
          <tr><td>{{ c.code }}</td><td><strong>{{ c.companyName }}</strong></td><td>{{ c.contactName }}</td><td>{{ c.email }}</td>
            <td>{{ c.phone }}</td><td>{{ c.city }}</td><td>{{ c.createdAt | date:'dd/MM/yyyy' }}</td>
            <td><span class="badge" [class]="c.active ? 'badge f-AVAILABLE' : 'badge s-CANCELLED'">{{ c.active ? 'Actif' : 'Désactivé' }}</span></td></tr>
        }</tbody>
      </table>
    </div>
  `,
  styles: [`.grid-form { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px 16px; } .full { grid-column: 1 / -1; }
    .filters { display: flex; gap: 12px; } .filters input { width: 340px; }`],
})
export class Clients implements OnInit {
  private readonly api = inject(ApiService);
  private readonly fb = inject(FormBuilder);
  protected readonly clients = signal<Client[]>([]);
  protected readonly showForm = signal(false);
  protected readonly error = signal('');
  protected q = '';
  /** Mêmes règles que la validation Bean Validation de client-service (double contrôle client / serveur). */
  protected readonly form = this.fb.nonNullable.group({
    companyName: ['', [Validators.required, Validators.maxLength(120)]],
    contactName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(120)]],
    phone: ['', Validators.pattern(/^\+?[0-9 ]{8,20}$/)],
    address: ['', Validators.maxLength(200)],
    city: ['', [Validators.required, Validators.maxLength(60)]],
  });

  ngOnInit(): void { this.load(); }
  load(): void { this.api.clients(this.q).subscribe((p) => this.clients.set(p.content)); }
  create(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.error.set('');
    const v = this.form.getRawValue();
    this.api.createClient({ ...v, phone: v.phone || null }).subscribe({
      next: () => { this.showForm.set(false); this.form.reset(); this.load(); },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
