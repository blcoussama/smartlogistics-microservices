import { AfterViewInit, Component, ElementRef, OnDestroy, effect, input, viewChild } from '@angular/core';
import * as L from 'leaflet';

export interface MapMarker { id: string | number; lat: number; lng: number; label: string; color: string; radius?: number; }
export interface MapLine { points: [number, number][]; color: string; dashed?: boolean; }

/** Carte Leaflet (fond OpenStreetMap) : marqueurs circulaires et tracés, mis à jour à chaque changement des entrées. */
@Component({
  selector: 'app-map',
  template: `<div #map class="map" [style.height]="height()"></div>`,
  styles: [`.map { width: 100%; border-radius: 12px; z-index: 0; }`],
})
export class MapView implements AfterViewInit, OnDestroy {
  readonly markers = input<MapMarker[]>([]);
  readonly lines = input<MapLine[]>([]);
  readonly height = input('460px');
  readonly fitOnce = input(true);

  private readonly el = viewChild.required<ElementRef<HTMLDivElement>>('map');
  private map?: L.Map;
  private layer = L.layerGroup();
  private fitted = false;

  constructor() {
    effect(() => this.render(this.markers(), this.lines()));
  }

  ngAfterViewInit(): void {
    this.map = L.map(this.el().nativeElement, { zoomControl: true }).setView([33.2, -6.5], 6);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 18,
      attribution: '&copy; contributeurs OpenStreetMap',
    }).addTo(this.map);
    this.layer.addTo(this.map);
    this.render(this.markers(), this.lines());
  }

  private render(markers: MapMarker[], lines: MapLine[]): void {
    if (!this.map) return;
    this.layer.clearLayers();
    lines.forEach((l) => L.polyline(l.points, { color: l.color, weight: 4, opacity: 0.8, dashArray: l.dashed ? '6 8' : undefined }).addTo(this.layer));
    markers.forEach((m) =>
      L.circleMarker([m.lat, m.lng], { radius: m.radius ?? 9, color: '#fff', weight: 2, fillColor: m.color, fillOpacity: 0.95 })
        .bindTooltip(m.label, { direction: 'top' })
        .addTo(this.layer));
    const pts: L.LatLngExpression[] = [...markers.map((m) => [m.lat, m.lng] as [number, number]), ...lines.flatMap((l) => l.points)];
    if (pts.length && (!this.fitted || !this.fitOnce())) {
      this.map.fitBounds(L.latLngBounds(pts), { padding: [40, 40], maxZoom: 10 });
      this.fitted = true;
    }
  }

  ngOnDestroy(): void {
    this.map?.remove();
  }
}
