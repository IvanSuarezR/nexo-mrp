import { computed, inject, Injectable, signal } from '@angular/core';
import {
  ArticuloResponse,
  ClasificacionAbc,
  TipoArticulo,
} from '@shared/models/articulo.models';
import { ArticulosService } from './articulos.service';
import { SessionResetService } from '@core/auth/session-reset.service';
import { DEFAULT_PAGE_SIZE, HIGHLIGHT_DURATION_MS } from '@shared/constants/ui.constants';

export type CampoOrdenacion = 'codigo' | 'descripcion' | 'leadTime' | 'consumoAnual';

@Injectable({ providedIn: 'root' })
export class ArticulosStore {
  private readonly articulosService = inject(ArticulosService);
  private readonly sessionReset = inject(SessionResetService);

  constructor() {
    this.sessionReset.register(() => this.reset());
  }

  reset(): void {
    this.articulos.set([]);
    this.loading.set(false);
    this.error.set(null);
    this.q.set('');
    this.tipo.set('');
    this.clase.set('');
    this.estado.set('TODOS');
    this.sortField.set(null);
    this.sortOrder.set(1);
    this.page.set(1);
    this.pageSize.set(DEFAULT_PAGE_SIZE);
    this.highlightedIds.set(new Set());
  }

  // Lista base entregada por backend
  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly loading = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  // Filtros
  readonly q = signal<string>('');
  readonly tipo = signal<TipoArticulo | ''>('');
  readonly clase = signal<ClasificacionAbc | ''>('');
  readonly estado = signal<'TODOS' | 'ACTIVOS' | 'INACTIVOS'>('TODOS');

  // Ordenamiento
  readonly sortField = signal<CampoOrdenacion | null>(null);
  readonly sortOrder = signal<1 | -1>(1);

  // Paginación
  readonly page = signal<number>(1);
  readonly pageSize = signal<number>(DEFAULT_PAGE_SIZE);

  // Resaltado temporal tras recálculo ABC (2 segundos)
  readonly highlightedIds = signal<Set<number>>(new Set());

  // Indicador si hay filtros aplicados
  readonly hayFiltrosActivos = computed(() => {
    return Boolean(
      this.q().trim() ||
        this.tipo() !== '' ||
        this.clase() !== '' ||
        this.estado() !== 'TODOS'
    );
  });

  // Lista filtrada en cliente (por estado) y ordenada
  readonly filtrados = computed(() => {
    const est = this.estado();
    let items = this.articulos().filter((a) => {
      if (est === 'ACTIVOS') return a.activo;
      if (est === 'INACTIVOS') return !a.activo;
      return true;
    });

    const field = this.sortField();
    const order = this.sortOrder();

    if (field) {
      items = [...items].sort((a, b) => {
        const valA: any = a[field];
        const valB: any = b[field];

        if (typeof valA === 'string') {
          return order * valA.localeCompare(valB ?? '');
        }
        return order * ((valA ?? 0) - (valB ?? 0));
      });
    }

    return items;
  });

  readonly totalFiltrados = computed(() => this.filtrados().length);

  // Paginados en memoria
  readonly paginados = computed(() => {
    const start = (this.page() - 1) * this.pageSize();
    return this.filtrados().slice(start, start + this.pageSize());
  });

  // Métodos de filtro y navegación
  setSearch(query: string): void {
    this.q.set(query);
    this.page.set(1);
    this.cargar();
  }

  setTipo(t: TipoArticulo | ''): void {
    this.tipo.set(t);
    this.page.set(1);
    this.cargar();
  }

  setClase(c: ClasificacionAbc | ''): void {
    this.clase.set(c);
    this.page.set(1);
    this.cargar();
  }

  setEstado(e: 'TODOS' | 'ACTIVOS' | 'INACTIVOS'): void {
    this.estado.set(e);
    this.page.set(1);
  }

  limpiarFiltros(): void {
    this.q.set('');
    this.tipo.set('');
    this.clase.set('');
    this.estado.set('TODOS');
    this.page.set(1);
    this.cargar();
  }

  toggleSort(field: CampoOrdenacion): void {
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

  // Carga desde Backend
  cargar(): void {
    this.loading.set(true);
    this.error.set(null);

    const filtros = {
      q: this.q().trim() || undefined,
      tipo: (this.tipo() || undefined) as TipoArticulo | undefined,
      clase: (this.clase() || undefined) as ClasificacionAbc | undefined,
    };

    this.articulosService.getArticulos(filtros).subscribe({
      next: (data) => {
        this.articulos.set(data ?? []);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No se pudo cargar el catálogo de artículos.');
        this.loading.set(false);
      },
    });
  }

  // Mutaciones en memoria
  agregarArticuloLocal(art: ArticuloResponse): void {
    this.articulos.update((list) => [art, ...list.filter((a) => a.id !== art.id)]);
  }

  actualizarArticuloLocal(art: ArticuloResponse): void {
    this.articulos.update((list) => list.map((a) => (a.id === art.id ? art : a)));
  }

  cambiarEstadoLocal(id: number, activo: boolean): void {
    this.articulos.update((list) =>
      list.map((a) => (a.id === id ? { ...a, activo } : a))
    );
  }

  destacarArticulos(ids: number[]): void {
    this.highlightedIds.set(new Set(ids));
    setTimeout(() => {
      this.highlightedIds.set(new Set());
    }, HIGHLIGHT_DURATION_MS);
  }
}
