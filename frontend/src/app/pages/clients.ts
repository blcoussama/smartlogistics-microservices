import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService, errorMessage } from '../core/api.service';
import { Client } from '../core/models';

@Component({
  selector: 'app-clients',
  imports: [FormsModule, DatePipe],
  template: `
    <header class="page-head"><div><h1>Clients</h1><p class="muted">{{ clients().length }} client(s)</p></div>
      <button (click)="showForm.set(!showForm())">{{ showForm() ? 'Fermer' : '+ Nouveau client' }}</button></header>
    @if (showForm()) {
      <form class="card form grid-form" (ngSubmit)="create()">
        <label>Raison sociale<input name="companyName" [(ngModel)]="form.companyName" required /></label>
        <label>Contact<input name="contactName" [(ngModel)]="form.contactName" required /></label>
        <label>E-mail<input name="email" type="email" [(ngModel)]="form.email" required /></label>
        <label>Téléphone<input name="phone" [(ngModel)]="form.phone" placeholder="+212 6…" /></label>
        <label>Adresse<input name="address" [(ngModel)]="form.address" /></label>
        <label>Ville<input name="city" [(ngModel)]="form.city" required /></label>
        @if (error()) { <p class="error full">{{ error() }}</p> }
        <div class="full"><button type="submit">Enregistrer</button></div>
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
  protected readonly clients = signal<Client[]>([]);
  protected readonly showForm = signal(false);
  protected readonly error = signal('');
  protected q = '';
  protected form = { companyName: '', contactName: '', email: '', phone: '', address: '', city: '' };
  ngOnInit(): void { this.load(); }
  load(): void { this.api.clients(this.q).subscribe((p) => this.clients.set(p.content)); }
  create(): void {
    this.error.set('');
    this.api.createClient({ ...this.form, phone: this.form.phone || null }).subscribe({
      next: () => { this.showForm.set(false); this.form = { companyName: '', contactName: '', email: '', phone: '', address: '', city: '' }; this.load(); },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
