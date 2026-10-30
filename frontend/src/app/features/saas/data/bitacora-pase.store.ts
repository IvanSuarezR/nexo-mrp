import { computed, inject, Injectable, signal } from '@angular/core';
import { SessionResetService } from '@core/auth/session-reset.service';

/**
 * Pase para leer las bitácoras de las empresas. Vive solo en memoria (no en el almacenamiento del
 * navegador): al recargar o cerrar la sesión hay que volver a escribir la clave.
 */
@Injectable({ providedIn: 'root' })
export class BitacoraPaseStore {
  private readonly paseState = signal<string | null>(null);
  private readonly venceState = signal<number>(0);
  private readonly ahora = signal(Date.now());

  readonly abierta = computed(() => !!this.paseState() && this.venceState() > this.ahora());
  readonly venceEn = computed(() => (this.venceState() ? new Date(this.venceState()) : null));

  constructor() {
    inject(SessionResetService).register(() => this.cerrar());
  }

  /** El pase si sigue vigente; si venció, lo descarta. */
  pase(): string | null {
    this.ahora.set(Date.now());
    if (!this.abierta()) {
      this.paseState.set(null);
      return null;
    }
    return this.paseState();
  }

  guardar(pase: string, venceEn: string): void {
    this.paseState.set(pase);
    this.venceState.set(new Date(venceEn).getTime());
    this.ahora.set(Date.now());
  }

  cerrar(): void {
    this.paseState.set(null);
    this.venceState.set(0);
  }
}
