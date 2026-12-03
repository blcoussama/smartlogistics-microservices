import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService, errorMessage, saveBlob } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { Invoice, Tariff } from '../core/models';

@Component({
  selector: 'app-invoices',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  template: `
    <header class="page-head"><div><h1>Factures</h1><p class="muted">Émises automatiquement à la livraison (événement Kafka), téléchargeables en PDF</p></div></header>
    @if (error()) { <p class="error">{{ error() }}</p> }
    <div class="card">
      <table class="table">
        <thead><tr><th>N°</th><th>Expédition</th><th>Client</th><th>Trajet</th><th>HT</th><th>TVA</th><th>TTC</th><th>Émise le</th><th>Statut</th><th></th></tr></thead>
        <tbody>@for (i of invoices(); track i.id) {
          <tr><td><strong>{{ i.number }}</strong></td><td><a [routerLink]="['/shipments', i.shipmentId]">{{ i.trackingNumber }}</a></td>
            <td>{{ i.clientName }}</td><td>{{ i.route }}</td><td>{{ i.amountHt | currency:'MAD':'symbol':'1.2-2' }}</td>
            <td>{{ i.tva | currency:'MAD':'symbol':'1.2-2' }}</td><td><strong>{{ i.amountTtc | currency:'MAD':'symbol':'1.2-2' }}</strong></td>
            <td>{{ i.issuedAt | date:'dd/MM/yyyy' }}</td>
            <td><span class="badge" [class]="i.status === 'PAID' ? 'badge f-AVAILABLE' : 'badge s-ASSIGNED'">{{ i.status === 'PAID' ? 'Réglée' : 'À régler' }}</span></td>
            <td class="nowrap"><button class="ghost small" (click)="pdf(i)">PDF</button>
              @if (auth.hasAny('ADMIN') && i.status === 'ISSUED') { <button class="small" (click)="pay(i)">Encaisser</button> }</td></tr>
        } @empty { <tr><td colspan="10" class="muted center">Aucune facture pour le moment.</td></tr> }</tbody>
      </table>
    </div>
    @if (tariff(); as t) {
      <div class="card tariff"><h3>Grille tarifaire en vigueur ({{ t.version }})</h3>
        <p>Prise en charge {{ t.baseFee | currency:'MAD':'symbol':'1.2-2' }} · {{ t.perKm }} MAD/km jusqu'à {{ t.degressiveFromKm }} km puis {{ t.perKmLong }} MAD/km ·
          {{ t.perKg }} MAD/kg · express +{{ t.expressSurchargePct }} % · TVA {{ t.tvaRate * 100 }} %</p></div>
    }
  `,
})
export class Invoices implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly auth = inject(AuthService);
  protected readonly invoices = signal<Invoice[]>([]);
  protected readonly tariff = signal<Tariff | null>(null);
  protected readonly error = signal('');
  ngOnInit(): void {
    this.load();
    this.api.tariff().subscribe((t) => this.tariff.set(t));
  }
  private load(): void { this.api.invoices().subscribe({ next: (p) => this.invoices.set(p.content), error: (e) => this.error.set(errorMessage(e)) }); }
  protected pdf(i: Invoice): void { this.api.invoicePdf(i.id).subscribe((b) => saveBlob(b, `${i.number}.pdf`)); }
  protected pay(i: Invoice): void { this.api.payInvoice(i.id).subscribe({ next: () => this.load(), error: (e) => this.error.set(errorMessage(e)) }); }
}
