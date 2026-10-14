import { computed, inject, Injectable, signal } from '@angular/core';
import { CampoOrdenacionSaldos, SaldoInventario } from '@shared/models/saldos-inventario.model';
import { DEFAULT_PAGE_SIZE, HIGHLIGHT_DURATION_MS } from '@shared/constants/ui.constants';
import { SaldosInventarioService } from './saldos-inventario.service';

@Injectable()
export class SaldosInventarioStore {
  private readonly saldosService = inject(SaldosInventarioService);

  // --- ESTADO BASE ---
  readonly saldos = signal<SaldoInventario[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  // --- FILTROS ---
  readonly almacenId = signal<number | null>(null);
  readonly ubicacionId = signal<number | null>(null);
  readonly search = signal<string>('');

  // --- ORDENAMIENTO ---
  readonly sortField = signal<CampoOrdenacionSaldos | null>(null);
  readonly sortOrder = signal<1 | -1>(1);

  // --- PAGINACIÓN ---
  readonly page = signal<number>(1);
  readonly pageSize = signal<number>(DEFAULT_PAGE_SIZE);

  // --- RESALTADO TEMPORAL TRAS MOVIMIENTO ---
  readonly highlightedIds = signal<Set<number>>(new Set());

  // --- SEÑALES COMPUTADAS ---
  readonly hayFiltrosActivos = computed(() => {
    return (
      this.almacenId() != null ||
      this.ubicacionId() != null ||
      this.search().trim().length > 0
    );
  });

  readonly filtrados = computed(() => {
    let result = [...this.saldos()];
    const almId = this.almacenId();
    const ubId = this.ubicacionId();
    const term = this.search().trim().toLowerCase();

    // 1. Filtro por almacén
    if (almId != null) {
      result = result.filter((s) => Number(s.idAlmacen) === Number(almId));
    }

    // 2. Filtro por ubicación (si está disponible en los datos)
    if (ubId != null) {
      result = result.filter((s) => s.idUbicacion != null && Number(s.idUbicacion) === Number(ubId));
    }

    // 3. Filtro por texto en código o descripción
    if (term) {
      result = result.filter((s) => {
        const codigo = s.codigoArticulo?.toLowerCase() ?? '';
        const desc = s.descripcionArticulo?.toLowerCase() ?? '';
        return codigo.includes(term) || desc.includes(term);
      });
    }

    // 4. Ordenamiento
    const field = this.sortField();
    const order = this.sortOrder();

    if (field) {
      result.sort((a, b) => {
        const valA = a[field];
        const valB = b[field];

        if (typeof valA === 'number' && typeof valB === 'number') {
          return order === 1 ? valA - valB : valB - valA;
        }

        const strA = (valA ?? '').toString().toLowerCase();
        const strB = (valB ?? '').toString().toLowerCase();
        return order === 1
          ? strA.localeCompare(strB, 'es', { numeric: true })
          : strB.localeCompare(strA, 'es', { numeric: true });
      });
    }

    return result;
  });

  readonly totalFiltrados = computed(() => this.filtrados().length);

  readonly totalGeneral = computed(() => this.saldos().length);

  readonly paginados = computed(() => {
    const list = this.filtrados();
    const p = this.page();
    const size = this.pageSize();
    const start = (p - 1) * size;
    return list.slice(start, start + size);
  });

  readonly totalDisponible = computed(() => {
    return this.filtrados().reduce((acc, s) => acc + (Number(s.cantidadDisponible) || 0), 0);
  });

  readonly totalReservado = computed(() => {
    return this.filtrados().reduce((acc, s) => acc + (Number(s.cantidadReservada) || 0), 0);
  });

  // --- MÉTODOS DE ACCIÓN ---
  cargar(): void {
    this.loading.set(true);
    this.error.set(null);

    // Nota: El backend soporta articuloId y almacenId opcionales, pero para un filtrado
    // reactivo local óptimo cargamos todos los saldos y filtramos en el cliente.
    this.saldosService.getSaldos().subscribe({
      next: (data) => {
        this.saldos.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar saldos de inventario:', err);
        this.error.set('No se pudieron cargar los saldos de inventario. Verifica la conexión con el servidor.');
        this.loading.set(false);
      },
    });
  }

  setAlmacenId(id: number | null): void {
    this.almacenId.set(id);
    this.ubicacionId.set(null); // Reiniciar ubicación al cambiar almacén
    this.page.set(1);
  }

  setUbicacionId(id: number | null): void {
    this.ubicacionId.set(id);
    this.page.set(1);
  }

  setSearch(term: string): void {
    this.search.set(term);
    this.page.set(1);
  }

  setSort(field: CampoOrdenacionSaldos): void {
    if (this.sortField() === field) {
      this.sortOrder.update((curr) => (curr === 1 ? -1 : 1));
    } else {
      this.sortField.set(field);
      this.sortOrder.set(1);
    }
  }

  setPage(page: number): void {
    this.page.set(page);
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }

  limpiarFiltros(): void {
    this.almacenId.set(null);
    this.ubicacionId.set(null);
    this.search.set('');
    this.page.set(1);
  }

  highlight(id: number, durationMs = HIGHLIGHT_DURATION_MS): void {
    this.highlightedIds.update((set) => {
      const next = new Set(set);
      next.add(id);
      return next;
    });

    setTimeout(() => {
      this.highlightedIds.update((set) => {
        const next = new Set(set);
        next.delete(id);
        return next;
      });
    }, durationMs);
  }
}
