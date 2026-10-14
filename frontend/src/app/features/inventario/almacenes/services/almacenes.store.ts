import { computed, inject, Injectable, signal } from '@angular/core';
import { Almacen } from '@shared/models/almacen.model';
import { DEFAULT_PAGE_SIZE, HIGHLIGHT_DURATION_MS } from '@shared/constants/ui.constants';
import { AlmacenesService } from './almacenes.service';

export type CampoOrdenacionAlmacenes = 'id' | 'nombre' | 'activo';
export type EstadoFiltroAlmacenes = 'TODOS' | 'ACTIVO' | 'INACTIVO';

@Injectable()
export class AlmacenesStore {
  private readonly almacenesService = inject(AlmacenesService);

  // --- ESTADO BASE ---
  readonly almacenes = signal<Almacen[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  // --- FILTROS ---
  readonly searchTerm = signal<string>('');
  readonly estadoFilter = signal<EstadoFiltroAlmacenes>('TODOS');

  // --- ORDENAMIENTO ---
  readonly sortField = signal<CampoOrdenacionAlmacenes>('id');
  readonly sortOrder = signal<1 | -1>(1);

  // --- PAGINACIÓN ---
  readonly page = signal<number>(1);
  readonly pageSize = signal<number>(DEFAULT_PAGE_SIZE);

  // --- RESALTADO TEMPORAL ---
  readonly highlightedIds = signal<Set<number>>(new Set());

  // --- COMPUTEDS ---
  readonly hayFiltrosActivos = computed(() => {
    return this.searchTerm().trim().length > 0 || this.estadoFilter() !== 'TODOS';
  });

  readonly filtrados = computed(() => {
    let result = [...this.almacenes()];
    const search = this.searchTerm().trim().toLowerCase();
    const estado = this.estadoFilter();

    // 1. Filtro por búsqueda de texto
    if (search) {
      result = result.filter(
        (a) =>
          a.nombre.toLowerCase().includes(search) ||
          `#${a.id}`.includes(search) ||
          String(a.id) === search
      );
    }

    // 2. Filtro por estado
    if (estado === 'ACTIVO') {
      result = result.filter((a) => a.activo);
    } else if (estado === 'INACTIVO') {
      result = result.filter((a) => !a.activo);
    }

    // 3. Ordenamiento
    const field = this.sortField();
    const order = this.sortOrder();

    result.sort((a, b) => {
      let comparison = 0;
      if (field === 'id') {
        comparison = a.id - b.id;
      } else if (field === 'nombre') {
        comparison = a.nombre.localeCompare(b.nombre, 'es', { numeric: true });
      } else if (field === 'activo') {
        comparison = (a.activo === b.activo ? 0 : a.activo ? -1 : 1);
      }
      return order === 1 ? comparison : -comparison;
    });

    return result;
  });

  readonly totalFiltrados = computed(() => this.filtrados().length);
  readonly totalGeneral = computed(() => this.almacenes().length);

  readonly activosCount = computed(() => this.almacenes().filter((a) => a.activo).length);
  readonly inactivosCount = computed(() => this.almacenes().filter((a) => !a.activo).length);

  readonly paginados = computed(() => {
    const list = this.filtrados();
    const p = this.page();
    const size = this.pageSize();
    const start = (p - 1) * size;
    return list.slice(start, start + size);
  });

  // --- ACCIONES ---
  cargar(): void {
    this.loading.set(true);
    this.error.set(null);

    this.almacenesService.getAlmacenes().subscribe({
      next: (data) => {
        this.almacenes.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar almacenes:', err);
        this.error.set('No se pudo conectar con el servicio de almacenes. Revisa tu conexión.');
        this.loading.set(false);
      },
    });
  }

  setSearch(term: string): void {
    this.searchTerm.set(term);
    this.page.set(1);
  }

  setEstado(estado: EstadoFiltroAlmacenes): void {
    this.estadoFilter.set(estado);
    this.page.set(1);
  }

  setSort(field: CampoOrdenacionAlmacenes): void {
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
    this.searchTerm.set('');
    this.estadoFilter.set('TODOS');
    this.page.set(1);
  }

  // Actualizaciones locales reactivas sin recargar toda la pantalla
  agregarLocal(nuevo: Almacen): void {
    this.almacenes.update((list) => [nuevo, ...list]);
    this.highlight(nuevo.id);
  }

  actualizarLocal(actualizado: Almacen): void {
    this.almacenes.update((list) =>
      list.map((a) => (a.id === actualizado.id ? actualizado : a))
    );
    this.highlight(actualizado.id);
  }

  desactivarLocal(id: number): void {
    this.almacenes.update((list) =>
      list.map((a) => (a.id === id ? { ...a, activo: false } : a))
    );
    this.highlight(id);
  }

  reactivarLocal(id: number): void {
    this.almacenes.update((list) =>
      list.map((a) => (a.id === id ? { ...a, activo: true } : a))
    );
    this.highlight(id);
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
