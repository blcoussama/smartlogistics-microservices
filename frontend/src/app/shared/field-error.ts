import { Component, computed, effect, input, signal } from '@angular/core';
import { AbstractControl } from '@angular/forms';

const MESSAGES: Record<string, (e: any) => string> = {
  required: () => 'Champ obligatoire',
  email: () => 'Adresse e-mail invalide',
  min: (e) => `Minimum ${e.min}`,
  max: (e) => `Maximum ${e.max}`,
  maxlength: (e) => `${e.requiredLength} caractères au maximum`,
  pattern: () => 'Format invalide',
  future: () => 'La date doit être dans le futur',
};

/**
 * Message d'erreur d'un contrôle de formulaire réactif, affiché une fois le champ touché ou modifié.
 * (Composants OnPush par défaut depuis Angular 22 : on suit les événements du contrôle dans un signal.)
 */
@Component({
  selector: 'app-field-error',
  template: `@if (visible()) { <small class="field-error">{{ message() }}</small> }`,
  styles: [`.field-error { color: #b91c1c; font-weight: 500; font-size: 12px; }`],
})
export class FieldError {
  readonly control = input<AbstractControl | null>(null);
  private readonly version = signal(0);

  constructor() {
    effect((onCleanup) => {
      const c = this.control();
      if (!c) return;
      const sub = c.events.subscribe(() => this.version.update((v) => v + 1));
      onCleanup(() => sub.unsubscribe());
    });
  }

  protected readonly visible = computed(() => {
    this.version();
    const c = this.control();
    return !!c && c.invalid && (c.touched || c.dirty);
  });

  protected readonly message = computed(() => {
    this.version();
    const errors = this.control()?.errors ?? {};
    const key = Object.keys(errors)[0];
    return key ? (MESSAGES[key]?.(errors[key]) ?? 'Valeur invalide') : '';
  });
}
