import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { ApiService } from '../core/api.service';
import { Notification } from '../core/models';

const CATEGORIES: Record<string, string> = {
  SHIPMENT_CREATED: 'Création', SHIPMENT_ASSIGNED: 'Affectation', SHIPMENT_PICKED_UP: 'Enlèvement', SHIPMENT_IN_TRANSIT: 'En route',
  SHIPMENT_DELIVERED: 'Livraison', SHIPMENT_CANCELLED: 'Annulation', DELAY_RISK: 'Risque de retard', INVOICE_ISSUED: 'Facture',
};

@Component({
  selector: 'app-notifications',
  imports: [DatePipe],
  template: `
    <header class="page-head"><div><h1>Notifications</h1><p class="muted">E-mails envoyés (RabbitMQ / Kafka → notification-service → SMTP)</p></div></header>
    <div class="list">
      @for (n of items(); track n.id) {
        <article class="card notif" [class.late]="n.category === 'DELAY_RISK'" (click)="open.set(open() === n.id ? null : n.id)">
          <div class="head"><span class="badge cat">{{ cat(n.category) }}</span><strong>{{ n.subject }}</strong>
            <small class="muted">{{ n.createdAt | date:'dd/MM/yyyy HH:mm' }} · {{ n.recipient }} · {{ n.status === 'SENT' ? 'envoyé' : 'échec' }}</small></div>
          @if (open() === n.id) { <pre>{{ n.body }}</pre> }
        </article>
      } @empty { <p class="muted">Aucune notification.</p> }
    </div>
  `,
  styles: [`.notif { cursor: pointer; margin-bottom: 10px; padding: 14px 18px; } .head { display: flex; gap: 12px; align-items: center; flex-wrap: wrap; }
    .head small { margin-left: auto; } .cat { background: var(--soft); color: var(--ink); } .notif.late .cat { background: #fee2e2; color: #b91c1c; }
    pre { white-space: pre-wrap; font-family: inherit; background: var(--soft); padding: 12px; border-radius: 8px; margin: 12px 0 0; }`],
})
export class Notifications implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly items = signal<Notification[]>([]);
  protected readonly open = signal<number | null>(null);
  ngOnInit(): void { this.api.notifications().subscribe((p) => this.items.set(p.content)); }
  protected cat(c: string): string { return CATEGORIES[c] ?? c; }
}
