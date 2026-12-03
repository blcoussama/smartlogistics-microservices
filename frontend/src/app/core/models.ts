export type Role = 'ADMIN' | 'DISPATCHER' | 'CLIENT' | 'DRIVER';
export type ShipmentStatus = 'CREATED' | 'ASSIGNED' | 'PICKED_UP' | 'IN_TRANSIT' | 'DELIVERED' | 'CANCELLED';

export interface Page<T> { content: T[]; totalElements: number; totalPages: number; number: number; size: number; }

export interface City { code: string; label: string; lat: number; lng: number; }

export interface HistoryEntry { status: ShipmentStatus; changedBy: string; comment: string | null; occurredAt: string; }

export interface Shipment {
  id: number; trackingNumber: string; clientId: number; clientName: string; clientVerified: boolean;
  origin: City; destination: City; distanceKm: number; weightKg: number; description: string | null;
  serviceLevel: 'STANDARD' | 'EXPRESS'; status: ShipmentStatus; vehicleId: number | null; driverId: number | null;
  priceHt: number | null; priceTtc: number | null; pricingSource: string | null; plannedDeliveryAt: string;
  deliveredAt: string | null; delayed: boolean; createdAt: string; updatedAt: string; history: HistoryEntry[];
}

export interface Quote {
  originCity: string; destinationCity: string; distanceKm: number; totalHt: number; tva: number; totalTtc: number;
  currency: string; source: string; tariffVersion: string; estimatedDeliveryAt: string;
}

export interface ShipmentStats {
  total: number; byStatus: Record<ShipmentStatus, number>; delayed: number; deliveredRevenue: number;
  lastSevenDays: { day: string; count: number }[];
}

export interface Client {
  id: number; code: string; companyName: string; contactName: string; email: string; phone: string | null;
  address: string | null; city: string; active: boolean; createdAt: string;
}

export interface Vehicle {
  id: number; plateNumber: string; type: 'VAN' | 'TRUCK' | 'SEMI_TRAILER'; model: string; capacityKg: number;
  status: 'AVAILABLE' | 'ON_MISSION' | 'MAINTENANCE'; currentShipmentId: number | null; homeCity: string;
}

export interface Driver {
  id: number; firstName: string; lastName: string; fullName: string; licenseNumber: string; phone: string | null;
  email: string | null; status: 'AVAILABLE' | 'ON_MISSION' | 'OFF_DUTY'; currentShipmentId: number | null;
}

export interface LiveView {
  shipmentId: number; trackingNumber: string; vehicleId: number; status: ShipmentStatus; originCity: string;
  destinationCity: string; destinationLat: number; destinationLng: number; lat: number; lng: number; speedKmh: number;
  remainingKm: number; estimatedArrival: string; plannedDeliveryAt: string; delayMinutes: number; delayRisk: boolean;
  timestamp: string;
}

export interface Position {
  shipmentId: number; lat: number; lng: number; speedKmh: number; remainingKm: number; estimatedArrival: string;
  delayRisk: boolean; timestamp: string;
}

export interface Invoice {
  id: number; number: string; shipmentId: number; trackingNumber: string; clientId: number; clientName: string;
  route: string; weightKg: number; serviceLevel: string; amountHt: number; tva: number; amountTtc: number;
  currency: string; status: 'ISSUED' | 'PAID'; deliveredAt: string | null; issuedAt: string; paidAt: string | null;
}

export interface BillingStats {
  issued: number; paid: number; outstandingTtc: number; paidTtc: number;
  revenueByMonth: { month: string; totalTtc: number }[];
}

export interface Tariff {
  version: string; baseFee: number; perKm: number; perKmLong: number; degressiveFromKm: number; perKg: number;
  expressSurchargePct: number; tvaRate: number; createdBy: string; createdAt: string;
}

export interface Notification {
  id: number; category: string; channel: string; recipient: string; subject: string; body: string;
  shipmentId: number | null; trackingNumber: string | null; status: 'SENT' | 'FAILED'; error: string | null; createdAt: string;
}

export interface DailyReport {
  day: string; created: number; delivered: number; onTime: number; onTimeRate: number | null; delayed: number;
  cancelled: number; revenueTtc: number; topRoutes: string; csvLines: number; generatedAt: string;
}

export interface JobExecution {
  id: number; day: string; status: string; exitCode: string; startTime: string; endTime: string; durationMs: number;
  steps: { name: string; status: string; read: number; written: number; commits: number }[];
}

export interface Trip {
  shipmentId: number; trackingNumber: string; vehicleId: number; route: string; totalKm: number; travelledKm: number;
  progressPct: number; speedKmh: number; paused: boolean; arrived: boolean;
}

export const STATUS_LABELS: Record<ShipmentStatus, string> = {
  CREATED: 'Créée', ASSIGNED: 'Affectée', PICKED_UP: 'Enlevée', IN_TRANSIT: 'En route', DELIVERED: 'Livrée', CANCELLED: 'Annulée',
};
