import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { CONFIG } from './config';
import {
  BillingStats, City, Client, DailyReport, Driver, Invoice, JobExecution, LiveView, Notification, Page, Position, Quote,
  Shipment, ShipmentStats, ShipmentStatus, Tariff, Trip, Vehicle,
} from './models';

/** Accès typé aux API des microservices, toutes servies par la Gateway (le jeton est ajouté par l'intercepteur). */
@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly api = CONFIG.apiUrl;

  private params(values: Record<string, string | number | boolean | null | undefined>): HttpParams {
    let p = new HttpParams();
    Object.entries(values).forEach(([k, v]) => { if (v !== null && v !== undefined && v !== '') p = p.set(k, String(v)); });
    return p;
  }

  // Expéditions
  cities() { return this.http.get<City[]>(`${this.api}/api/shipments/cities`); }
  shipments(f: { status?: string; delayed?: boolean | null; q?: string; page?: number; size?: number }) {
    return this.http.get<Page<Shipment>>(`${this.api}/api/shipments`, { params: this.params(f) });
  }
  shipment(id: number) { return this.http.get<Shipment>(`${this.api}/api/shipments/${id}`); }
  quote(body: unknown) { return this.http.post<Quote>(`${this.api}/api/shipments/quote`, body); }
  createShipment(body: unknown) { return this.http.post<Shipment>(`${this.api}/api/shipments`, body); }
  assign(id: number, vehicleId: number, driverId: number) {
    return this.http.post<Shipment>(`${this.api}/api/shipments/${id}/assign`, { vehicleId, driverId });
  }
  changeStatus(id: number, status: ShipmentStatus, comment?: string) {
    return this.http.post<Shipment>(`${this.api}/api/shipments/${id}/status`, { status, comment });
  }
  shipmentStats() { return this.http.get<ShipmentStats>(`${this.api}/api/shipments/stats`); }

  // Clients
  clients(q = '', page = 0) { return this.http.get<Page<Client>>(`${this.api}/api/clients`, { params: this.params({ q, page, size: 50 }) }); }
  myClient() { return this.http.get<Client>(`${this.api}/api/clients/me`); }
  createClient(body: unknown) { return this.http.post<Client>(`${this.api}/api/clients`, body); }

  // Flotte
  vehicles(status?: string) { return this.http.get<Vehicle[]>(`${this.api}/api/fleet/vehicles`, { params: this.params({ status }) }); }
  drivers(status?: string) { return this.http.get<Driver[]>(`${this.api}/api/fleet/drivers`, { params: this.params({ status }) }); }
  me() { return this.http.get<Driver>(`${this.api}/api/fleet/drivers/me`); }

  // Suivi
  live() { return this.http.get<LiveView[]>(`${this.api}/api/tracking/live`); }
  shipmentLive(id: number) { return this.http.get<LiveView>(`${this.api}/api/tracking/shipments/${id}/live`); }
  positions(id: number) { return this.http.get<Position[]>(`${this.api}/api/tracking/shipments/${id}/positions`); }

  // Facturation
  invoices(status?: string) { return this.http.get<Page<Invoice>>(`${this.api}/api/billing/invoices`, { params: this.params({ status, size: 100 }) }); }
  invoicePdf(id: number) { return this.http.get(`${this.api}/api/billing/invoices/${id}/pdf`, { responseType: 'blob' }); }
  payInvoice(id: number) { return this.http.post<Invoice>(`${this.api}/api/billing/invoices/${id}/pay`, {}); }
  billingStats() { return this.http.get<BillingStats>(`${this.api}/api/billing/stats`); }
  tariff() { return this.http.get<Tariff>(`${this.api}/api/billing/tariff`); }

  // Notifications
  notifications() { return this.http.get<Page<Notification>>(`${this.api}/api/notifications`, { params: this.params({ size: 100 }) }); }

  // Rapports
  reports() { return this.http.get<DailyReport[]>(`${this.api}/api/reports/daily`); }
  runReport(day?: string) { return this.http.post<JobExecution>(`${this.api}/api/reports/daily/run`, {}, { params: this.params({ day }) }); }
  reportCsv(day: string) { return this.http.get(`${this.api}/api/reports/daily/${day}/csv`, { responseType: 'blob' }); }
  executions() { return this.http.get<JobExecution[]>(`${this.api}/api/reports/executions`); }
  overview() {
    return this.http.get<{ byStatus: { status: string; count: number }[]; byDestination: { city: string; count: number }[];
      revenueTtc: number; averageDeliveryHours: number }>(`${this.api}/api/reports/overview`);
  }

  // Simulateur
  trips() { return this.http.get<Trip[]>(`${this.api}/api/simulator/trips`); }
  setSpeed(id: number, speedKmh: number) { return this.http.post<Trip>(`${this.api}/api/simulator/trips/${id}/speed`, { speedKmh }); }
  togglePause(id: number) { return this.http.post<Trip>(`${this.api}/api/simulator/trips/${id}/pause`, {}); }
}

/** Télécharge un Blob sous le nom donné. */
export function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

/** Message lisible d'une erreur HTTP (ProblemDetail des services). */
export function errorMessage(e: any): string {
  const p = e?.error;
  if (p?.errors) return Object.values(p.errors).join(' · ');
  return p?.detail ?? p?.title ?? (e?.status === 0 ? 'Service injoignable' : `Erreur ${e?.status ?? ''}`);
}
