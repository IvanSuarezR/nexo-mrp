import { computed, inject, Injectable, signal } from '@angular/core';
import { SessionResetService } from '@core/auth/session-reset.service';
import { MpsResponse } from '../models/mps.models';
import { MpsService } from './mps.service';

/**
 * Estado de la grilla MPS (HU-17).
 *
 * Los filtros (artículo, año y rango de semanas) se resuelven en el backend, que ya los soporta.
 * El orden y la paginación los gestiona `p-table` en la tabla presentacional.
 */
@Injectable({ providedIn: 'root' })
export class MpsStore {
  private readonly mpsService = inject(MpsService);
  private readonly sessionReset = inject(SessionResetService);

  constructor() {
    this.sessionReset.register(() => this.reset());
  }

  reset(): void {
    this.filas.set([]);
    this.loading.set(false);
    this.error.set(null);
    this.idArticulo.set(null);
    this.anio.set(null);
    this.semanaDesde.set(null);
    this.semanaHasta.set(null);
  }

  readonly filas = signal<MpsResponse[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  readonly idArticulo = signal<number | null>(null);
  readonly anio = signal<number | null>(null);
  readonly semanaDesde = signal<number | null>(null);
  readonly semanaHasta = signal<number | null>(null);

  readonly hayFiltrosActivos = computed(
    () =>
      this.idArticulo() !== null ||
      this.anio() !== null ||
      this.semanaDesde() !== null ||
      this.semanaHasta() !== null,
  );

  setArticulo(value: number | null): void {
    this.idArticulo.set(value);
    this.cargar();
  }

  setAnio(value: number | null): void {
    this.anio.set(value);
    this.cargar();
  }

  setSemanaDesde(value: number | null): void {
    this.semanaDesde.set(value);
    this.cargar();
  }

  setSemanaHasta(value: number | null): void {
    this.semanaHasta.set(value);
    this.cargar();
  }

  limpiarFiltros(): void {
    this.idArticulo.set(null);
    this.anio.set(null);
    this.semanaDesde.set(null);
    this.semanaHasta.set(null);
    this.cargar();
  }

  cargar(): void {
    this.loading.set(true);
    this.error.set(null);

    this.mpsService
      .getMps({
        idArticulo: this.idArticulo() ?? undefined,
        anio: this.anio() ?? undefined,
        semanaDesde: this.semanaDesde() ?? undefined,
        semanaHasta: this.semanaHasta() ?? undefined,
      })
      .subscribe({
        next: (data) => {
          this.filas.set(data ?? []);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(
            err.error?.message ?? err.error?.detail ?? 'No se pudo cargar la grilla del MPS.',
          );
          this.loading.set(false);
        },
      });
  }

  reemplazar(filas: MpsResponse[]): void {
    this.filas.set(filas ?? []);
  }

  agregarLocal(fila: MpsResponse): void {
    this.filas.update((list) => [fila, ...list.filter((f) => f.id !== fila.id)]);
  }

  actualizarLocal(fila: MpsResponse): void {
    this.filas.update((list) => list.map((f) => (f.id === fila.id ? fila : f)));
  }

  eliminarLocal(id: number): void {
    this.filas.update((list) => list.filter((f) => f.id !== id));
  }
}
