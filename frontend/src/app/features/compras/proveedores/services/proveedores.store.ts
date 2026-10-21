import { computed, inject, Injectable, signal } from '@angular/core';
import { SessionResetService } from '@core/auth/session-reset.service';
import { DEFAULT_PAGE_SIZE } from '@shared/constants/ui.constants';
import {
  CampoOrdenacionProveedor,
  EstadoProveedorFiltro,
  ProveedorResponse,
} from '../models/proveedor.models';
import { ProveedoresService } from './proveedores.service';

/**
 * Estado de la vista de proveedores (HU-25).
 * Filtra el estado en cliente (como `ArticulosStore`) y busca por razón social en backend.
 */
@Injectable({ providedIn: 'root' })
export class ProveedoresStore {
  private readonly proveedoresService = inject(ProveedoresService);
  private readonly sessionReset = inject(SessionResetService);

  constructor() {
    this.sessionReset.register(() => this.reset());
  }

  reset(): void {
    this.proveedores.set([]);
    this.loading.set(false);
    this.error.set(null);
    this.q.set('');
    this.estado.set('TODOS');
    this.sortField.set(null);
    this.sortOrder.set(1);
    this.page.set(1);
    this.pageSize.set(DEFAULT_PAGE_SIZE);
  }

  readonly proveedores = signal<ProveedorResponse[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  readonly q = signal<string>('');
  readonly estado = signal<EstadoProveedorFiltro>('TODOS');

  readonly sortField = signal<CampoOrdenacionProveedor | null>(null);
  readonly sortOrder = signal<1 | -1>(1);

  readonly page = signal<number>(1);
  readonly pageSize = signal<number>(DEFAULT_PAGE_SIZE);

  readonly hayFiltrosActivos = computed(
    () => Boolean(this.q().trim()) || this.estado() !== 'TODOS',
  );

  /** Lista filtrada por estado y ordenada en cliente. */
  readonly filtrados = computed(() => {
    const est = this.estado();
    let items = this.proveedores().filter((p) => {
      if (est === 'ACTIVOS') return p.activo;
      if (est === 'INACTIVOS') return !p.activo;
      return true;
    });

    const field = this.sortField();
    const order = this.sortOrder();

    if (field) {
      items = [...items].sort((a, b) => {
        if (field === 'razonSocial') {
          return order * a.razonSocial.localeCompare(b.razonSocial ?? '');
        }
        return order * ((a.leadTimeDias ?? 0) - (b.leadTimeDias ?? 0));
      });
    }

    return items;
  });

  readonly totalFiltrados = computed(() => this.filtrados().length);

  readonly paginados = computed(() => {
    const start = (this.page() - 1) * this.pageSize();
    return this.filtrados().slice(start, start + this.pageSize());
  });

  setSearch(query: string): void {
    this.q.set(query);
    this.page.set(1);
    this.cargar();
  }

  setEstado(e: EstadoProveedorFiltro): void {
    this.estado.set(e);
    this.page.set(1);
  }

  limpiarFiltros(): void {
    this.q.set('');
    this.estado.set('TODOS');
    this.page.set(1);
    this.cargar();
  }

  toggleSort(field: CampoOrdenacionProveedor): void {
    if (this.sortField() === field) {
      this.sortOrder.update((o) => (o === 1 ? -1 : 1));
    } else {
      this.sortField.set(field);
      this.sortOrder.set(1);
    }
  }

  setPage(p: number): void {
    this.page.set(p);
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }

  cargar(): void {
    this.loading.set(true);
    this.error.set(null);

    this.proveedoresService
      .getProveedores({ razonSocial: this.q().trim() || undefined })
      .subscribe({
        next: (data) => {
          this.proveedores.set(data ?? []);
          this.loading.set(false);
        },
        error: () => {
          this.error.set('No se pudo cargar el catálogo de proveedores.');
          this.loading.set(false);
        },
      });
  }

  agregarProveedorLocal(proveedor: ProveedorResponse): void {
    this.proveedores.update((list) => [
      proveedor,
      ...list.filter((p) => p.id !== proveedor.id),
    ]);
  }

  actualizarProveedorLocal(proveedor: ProveedorResponse): void {
    this.proveedores.update((list) => list.map((p) => (p.id === proveedor.id ? proveedor : p)));
  }

  cambiarEstadoLocal(id: number, activo: boolean): void {
    this.proveedores.update((list) => list.map((p) => (p.id === id ? { ...p, activo } : p)));
  }
}
