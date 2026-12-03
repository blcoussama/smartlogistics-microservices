import { Component, computed, input } from '@angular/core';
import { STATUS_LABELS, ShipmentStatus } from '../core/models';

@Component({
  selector: 'app-status',
  template: `<span class="badge" [class]="'badge s-' + status()">{{ label() }}</span>@if (delayed()) {<span class="badge s-late">Retard</span>}`,
})
export class StatusBadge {
  readonly status = input.required<ShipmentStatus>();
  readonly delayed = input(false);
  readonly label = computed(() => STATUS_LABELS[this.status()] ?? this.status());
}
