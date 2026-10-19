import { computed, inject, Injectable, signal } from '@angular/core';
import { SessionResetService } from '@core/auth/session-reset.service';
import { DEFAULT_PAGE_SIZE } from '@shared/constants/ui.constants';
import { EstadoPedido, PedidoResponse } from '../models/pedido.models';
import { PedidosService } from './pedidos.service';

export type CampoOrdenacionPedido = 'codigoPedido' | 'cliente' | 'fechaComprometida';

/**
 * Estado de la vista de pedidos de clientes (HU-16).
 *
 * A diferencia de otros catálogos, aquí los filtros (cliente, estado y rango de fechas) se
 * resuelven en el backend porque `GET /api/pedidos-clientes` ya los soporta; el orden se aplica
 * en cliente sobre el resultado.
 */
@Injectable({ providedIn: 'root' })
export class PedidosStore {
  private readonly pedidosService = inject(PedidosService);
  private readonly sessionReset = inject(SessionResetService);

  constructor() {
    this.sessionReset.register(() => this.reset());
  }

  reset(): void {
    this.pedidos.set([]);
    this.loading.set(false);
    this.error.set(null);
    this.cliente.set('');
    this.estado.set(null);
    this.desde.set('');
    this.hasta.set('');
    this.sortField.set(null);
    this.sortOrder.set(1);
    this.page.set(1);
    this.pageSize.set(DEFAULT_PAGE_SIZE);
  }

  readonly pedidos = signal<PedidoResponse[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  readonly cliente = signal<string>('');
  readonly estado = signal<EstadoPedido | null>(null);
  readonly desde = signal<string>('');
  readonly hasta = signal<string>('');

  readonly sortField = signal<CampoOrdenacionPedido | null>(null);
  readonly sortOrder = signal<1 | -1>(1);

  readonly page = signal<number>(1);
  readonly pageSize = signal<number>(DEFAULT_PAGE_SIZE);

  readonly hayFiltrosActivos = computed(
    () =>
      Boolean(this.cliente().trim()) ||
      this.estado() !== null ||
      Boolean(this.desde()) ||
      Boolean(this.hasta()),
  );

  /** Resultado ya filtrado por el backend, ordenado en cliente. */
  readonly filtrados = computed(() => {
    const items = this.pedidos();
    const field = this.sortField();
    const order = this.sortOrder();
    if (!field) return items;

    return [...items].sort((a, b) => {
      if (field === 'fechaComprometida') {
        return order * a.fechaComprometida.localeCompare(b.fechaComprometida);
      }
      return order * a[field].localeCompare(b[field] ?? '');
    });
  });

  readonly totalFiltrados = computed(() => this.filtrados().length);

  readonly paginados = computed(() => {
    const start = (this.page() - 1) * this.pageSize();
    return this.filtrados().slice(start, start + this.pageSize());
  });

  setCliente(value: string): void {
    this.cliente.set(value);
    this.page.set(1);
    this.cargar();
  }

  setEstado(value: EstadoPedido | null): void {
    this.estado.set(value);
    this.page.set(1);
    this.cargar();
  }

  setDesde(value: string): void {
    this.desde.set(value);
    this.page.set(1);
    this.cargar();
  }

  setHasta(value: string): void {
    this.hasta.set(value);
    this.page.set(1);
    this.cargar();
  }

  limpiarFiltros(): void {
    this.cliente.set('');
    this.estado.set(null);
    this.desde.set('');
    this.hasta.set('');
    this.page.set(1);
    this.cargar();
  }

  toggleSort(field: CampoOrdenacionPedido): void {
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

    this.pedidosService
      .getPedidos({
        estado: this.estado() ?? undefined,
        cliente: this.cliente().trim() || undefined,
        desde: this.desde() || undefined,
        hasta: this.hasta() || undefined,
      })
      .subscribe({
        next: (data) => {
          this.pedidos.set(data ?? []);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(
            err.error?.message ??
              err.error?.detail ??
              'No se pudo cargar la lista de pedidos de clientes.',
          );
          this.loading.set(false);
        },
      });
  }

  agregarPedidoLocal(pedido: PedidoResponse): void {
    this.pedidos.update((list) => [pedido, ...list.filter((p) => p.id !== pedido.id)]);
  }

  actualizarPedidoLocal(pedido: PedidoResponse): void {
    this.pedidos.update((list) => list.map((p) => (p.id === pedido.id ? pedido : p)));
  }

  cancelarLocal(id: number): void {
    this.pedidos.update((list) =>
      list.map((p) => (p.id === id ? { ...p, estado: 'CANCELADO' as EstadoPedido } : p)),
    );
  }
}
