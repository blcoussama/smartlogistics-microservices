import { Injectable, OnDestroy, inject, signal } from '@angular/core';
import { Client, StompSubscription } from '@stomp/stompjs';
import { AuthService } from './auth.service';
import { CONFIG } from './config';
import { LiveView } from './models';

interface Wanted { destination: string; handler: (v: LiveView) => void; sub?: StompSubscription; }

/**
 * Flux temps réel : STOMP sur WebSocket (tracking-service, via la Gateway). Le jeton est envoyé dans la trame CONNECT
 * (un navigateur ne peut pas mettre d'en-tête Authorization sur l'ouverture d'un WebSocket). Les abonnements sont
 * rejoués à chaque (re)connexion.
 */
@Injectable({ providedIn: 'root' })
export class LiveService implements OnDestroy {
  private readonly auth = inject(AuthService);
  private readonly wanted = new Map<number, Wanted>();
  private seq = 0;
  private readonly client = new Client({
    brokerURL: CONFIG.wsUrl,
    reconnectDelay: 3000,
    beforeConnect: async (c) => { c.connectHeaders = { Authorization: `Bearer ${await this.auth.token()}` }; },
    onConnect: () => {
      this.connected.set(true);
      this.wanted.forEach((w) => this.open(w));
    },
    onWebSocketClose: () => this.connected.set(false),
    onStompError: (frame) => console.warn('STOMP :', frame.headers['message']),
  });
  readonly connected = signal(false);

  private open(w: Wanted): void {
    w.sub = this.client.subscribe(w.destination, (m) => w.handler(JSON.parse(m.body)));
  }

  /** S'abonne à une destination (/topic/live, /topic/shipments/{id}) ; renvoie la fonction de désabonnement. */
  subscribe(destination: string, handler: (v: LiveView) => void): () => void {
    if (!this.client.active) this.client.activate();
    const id = ++this.seq;
    const w: Wanted = { destination, handler };
    this.wanted.set(id, w);
    if (this.client.connected) this.open(w);
    return () => {
      w.sub?.unsubscribe();
      this.wanted.delete(id);
    };
  }

  ngOnDestroy(): void {
    void this.client.deactivate();
  }
}
