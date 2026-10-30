import { computed, inject, Injectable, signal } from '@angular/core';
import { MiSuscripcionResponse } from './saas.models';
import { SessionResetService } from '@core/auth/session-reset.service';

/**
 * Estado reactivo de la suscripción activa de la empresa.
 * Se registra en SessionResetService para limpiar al cerrar sesión
 * (evita que una empresa vea datos cacheados de otra).
 */
@Injectable({ providedIn: 'root' })
export class SaasStore {
  private readonly sessionReset = inject(SessionResetService);

  private readonly _suscripcion = signal<MiSuscripcionResponse | null>(null);
  private readonly _loading = signal<boolean>(false);
  private readonly _error = signal<string | null>(null);

  readonly suscripcion = this._suscripcion.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly error = this._error.asReadonly();

  /** true si la suscripción está activa según el estado reportado por el backend */
  readonly activa = computed(() => this._suscripcion()?.estado === 'ACTIVA');

  constructor() {
    // Registrar reset al cerrar sesión
    this.sessionReset.register(() => this.reset());
  }

  setSuscripcion(data: MiSuscripcionResponse | null): void {
    this._suscripcion.set(data);
  }

  setLoading(v: boolean): void {
    this._loading.set(v);
  }

  setError(msg: string | null): void {
    this._error.set(msg);
  }

  reset(): void {
    this._suscripcion.set(null);
    this._loading.set(false);
    this._error.set(null);
  }
}
