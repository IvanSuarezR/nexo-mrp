import { ChangeDetectionStrategy, Component, OnDestroy, signal } from '@angular/core';
import {
  guardarPreferenciaVoz,
  hablar,
  leerPreferenciaVoz,
  PreferenciaVoz,
} from '@core/voz/preferencia-voz';

/** Voz y velocidad con que el asistente de reportes lee sus respuestas en este dispositivo. */
@Component({
  selector: 'app-voz-asistente',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (disponible) {
      <section class="space-y-4 rounded-xl border border-line bg-card p-5 shadow-xs" aria-labelledby="voz-titulo">
        <div class="flex items-start gap-3">
          <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-brand-soft text-brand">
            <i class="pi pi-volume-up" aria-hidden="true"></i>
          </span>
          <div>
            <h2 id="voz-titulo" class="text-base font-bold text-ink">Voz del asistente</h2>
            <p class="text-xs text-muted">Cómo te lee las respuestas el asistente de reportes en este dispositivo.</p>
          </div>
        </div>
        <div class="grid gap-4 sm:grid-cols-2">
          <div class="space-y-1">
            <label for="voz-nombre" class="text-xs font-semibold text-ink">Voz</label>
            <select id="voz-nombre" class="h-9 w-full rounded-lg border border-line bg-card px-3 text-xs text-ink"
              (change)="elegirVoz($any($event.target).value)">
              <option value="" [selected]="!preferencia().voz">La del sistema</option>
              @for (voz of voces(); track voz.name) {
                <option [value]="voz.name" [selected]="voz.name === preferencia().voz">{{ voz.name }}</option>
              }
            </select>
          </div>
          <div class="space-y-1">
            <label for="voz-velocidad" class="text-xs font-semibold text-ink">
              Velocidad: {{ preferencia().velocidad }}×
            </label>
            <input id="voz-velocidad" type="range" min="0.75" max="1.5" step="0.25" class="h-9 w-full accent-brand"
              [value]="preferencia().velocidad" (input)="elegirVelocidad(+$any($event.target).value)" />
          </div>
        </div>
        <button type="button" (click)="probar()"
          class="inline-flex h-9 items-center gap-1.5 rounded-lg border border-line px-3.5 text-xs font-semibold text-ink hover:bg-subtle">
          <i class="pi pi-play text-xs" aria-hidden="true"></i>Probar voz
        </button>
      </section>
    }
  `,
})
export class VozAsistente implements OnDestroy {
  protected readonly disponible = 'speechSynthesis' in window;
  protected readonly preferencia = signal<PreferenciaVoz>(leerPreferenciaVoz());
  protected readonly voces = signal<SpeechSynthesisVoice[]>([]);

  // El navegador carga las voces cuando quiere: pueden llegar después de abrir la pantalla.
  private readonly cargarVoces = () => {
    const todas = window.speechSynthesis.getVoices();
    const enEspanol = todas.filter((voz) => voz.lang.toLowerCase().startsWith('es'));
    this.voces.set(enEspanol.length ? enEspanol : todas);
  };

  constructor() {
    if (this.disponible) {
      this.cargarVoces();
      window.speechSynthesis.addEventListener?.('voiceschanged', this.cargarVoces);
    }
  }

  ngOnDestroy(): void {
    if (this.disponible) {
      window.speechSynthesis.removeEventListener?.('voiceschanged', this.cargarVoces);
    }
  }

  protected elegirVoz(voz: string): void {
    this.actualizar({ ...this.preferencia(), voz: voz || null });
  }

  protected elegirVelocidad(velocidad: number): void {
    this.actualizar({ ...this.preferencia(), velocidad });
  }

  protected probar(): void {
    hablar('Hola, así te leeré las respuestas del asistente de reportes.');
  }

  private actualizar(preferencia: PreferenciaVoz): void {
    this.preferencia.set(preferencia);
    guardarPreferenciaVoz(preferencia);
  }
}
