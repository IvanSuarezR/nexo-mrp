import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Almacen } from '../almacenes/models/almacen.model';
import { StockResponse } from '../movimientos/models/movimiento.model';
import { SaldosService } from './services/saldos.service';

type SortField = 'codigoArticulo' | 'descripcionArticulo' | 'nombreAlmacen' | 'cantidadDisponible' | 'cantidadReservada' | 'unidadMedida';

@Component({
  selector: 'app-saldos',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, DecimalPipe],
  templateUrl: './saldos.html',
})
export class Saldos implements OnInit {
  private readonly saldosService = inject(SaldosService);

  // --- ESTADO PRINCIPAL ---
  readonly saldos = signal<StockResponse[]>([]);
  readonly almacenes = signal<Almacen[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // --- FILTROS ---
  readonly selectedAlmacenId = signal<number | null>(null);
  readonly searchTerm = signal<string>('');

  // --- PAGINACIÓN ---
  readonly currentPage = signal<number>(1);
  readonly pageSize = signal<number>(10);

  // --- ORDENAMIENTO ---
  readonly sortField = signal<SortField>('codigoArticulo');
  readonly sortAsc = signal<boolean>(true);

  // --- COMPUTED SIGNALS ---

  readonly saldosFiltrados = computed(() => {
    const term = this.searchTerm().toLowerCase().trim();
    const almId = this.selectedAlmacenId();
    let lista = this.saldos();

    // Filtro por almacén
    if (almId != null) {
      lista = lista.filter((s) => Number(s.idAlmacen) === Number(almId));
    }

    // Filtro por texto (código o descripción)
    if (term) {
      lista = lista.filter(
        (s) =>
          s.codigoArticulo?.toLowerCase().includes(term) ||
          s.descripcionArticulo?.toLowerCase().includes(term)
      );
    }

    // Ordenamiento
    const field = this.sortField();
    const asc = this.sortAsc();
    return [...lista].sort((a, b) => {
      const va = a[field] ?? '';
      const vb = b[field] ?? '';
      if (typeof va === 'number' && typeof vb === 'number') {
        return asc ? va - vb : vb - va;
      }
      return asc
        ? String(va).localeCompare(String(vb))
        : String(vb).localeCompare(String(va));
    });
  });

  readonly totalRegistros = computed(() => this.saldosFiltrados().length);

  readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.totalRegistros() / this.pageSize()))
  );

  readonly saldosPaginados = computed(() => {
    const page = Math.min(this.currentPage(), this.totalPages());
    const size = this.pageSize();
    const start = (page - 1) * size;
    return this.saldosFiltrados().slice(start, start + size);
  });

  readonly pageNumbers = computed(() =>
    Array.from({ length: this.totalPages() }, (_, i) => i + 1)
  );

  // Totales de métricas superiores
  readonly totalDisponible = computed(() =>
    this.saldosFiltrados().reduce((acc, s) => acc + (Number(s.cantidadDisponible) || 0), 0)
  );
  readonly totalReservado = computed(() =>
    this.saldosFiltrados().reduce((acc, s) => acc + (Number(s.cantidadReservada) || 0), 0)
  );
  readonly totalArticulosConStock = computed(() =>
    this.saldosFiltrados().filter((s) => (Number(s.cantidadDisponible) || 0) > 0).length
  );
  readonly totalArticulosSinStock = computed(() =>
    this.saldosFiltrados().filter((s) => (Number(s.cantidadDisponible) || 0) <= 0).length
  );

  readonly selectedAlmacenNombre = computed(() => {
    const id = this.selectedAlmacenId();
    if (!id) return '';
    return this.almacenes().find((a) => a.id === id)?.nombre ?? 'Almacén seleccionado';
  });

  ngOnInit(): void {
    this.cargarDatos();
  }

  cargarDatos(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    // Cargar almacenes para el selector
    this.saldosService.getAlmacenes().subscribe({
      next: (alms) => {
        this.almacenes.set(alms.filter((a) => a.activo));
      },
      error: (err) => console.warn('No se pudo cargar almacenes:', err),
    });

    // Cargar todos los saldos (sin filtros de backend para filtrado local reactivo)
    this.saldosService.getSaldos().subscribe({
      next: (data) => {
        this.saldos.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar saldos:', err);
        this.errorMessage.set('No se pudo conectar con el servicio de saldos de inventario.');
        this.loading.set(false);
      },
    });
  }

  refrescar(): void {
    this.searchTerm.set('');
    this.selectedAlmacenId.set(null);
    this.currentPage.set(1);
    this.cargarDatos();
  }

  onAlmacenChange(val: number | string | null): void {
    const id = val != null && val !== '' ? Number(val) : null;
    this.selectedAlmacenId.set(id);
    this.currentPage.set(1);
  }

  onSearchChange(term: string): void {
    this.searchTerm.set(term);
    this.currentPage.set(1);
  }

  toggleSort(field: SortField): void {
    if (this.sortField() === field) {
      this.sortAsc.update((v) => !v);
    } else {
      this.sortField.set(field);
      this.sortAsc.set(true);
    }
  }

  cambiarPagina(pagina: number): void {
    if (pagina >= 1 && pagina <= this.totalPages()) {
      this.currentPage.set(pagina);
    }
  }

  cambiarPageSize(size: number): void {
    this.pageSize.set(Number(size));
    this.currentPage.set(1);
  }

  getStockClass(disponible: number): string {
    if (disponible <= 0) return 'text-rose-600 font-bold';
    if (disponible < 50) return 'text-amber-600 font-semibold';
    return 'text-emerald-700 font-semibold';
  }

  getStockBadge(disponible: number): { label: string; css: string } {
    if (disponible <= 0)
      return { label: 'Sin stock', css: 'bg-rose-50 text-rose-700 border-rose-200' };
    if (disponible < 50)
      return { label: 'Stock bajo', css: 'bg-amber-50 text-amber-700 border-amber-200' };
    return { label: 'Con stock', css: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
  }
}
