import { CommonModule, DecimalPipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Almacen } from '../../../shared/models/almacen.model';
import { ArticuloResponse } from '../../../shared/models/articulo.models';
import {
  KardexFiltros,
  TipoMovimiento,
} from '../models/kardex.model';
import { Movimiento } from '../../../shared/models/movimiento.model';
import { AlmacenesService } from '../../almacenes/services/almacenes.service';
import { ArticulosService } from '../../articulos/services/articulos.service';
import { MovimientosService } from '../services/movimientos.service';

@Component({
  selector: 'app-kardex',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, DecimalPipe],
  templateUrl: './kardex.html',
})
export class Kardex implements OnInit {
  private readonly movimientosService = inject(MovimientosService);
  private readonly articulosService = inject(ArticulosService);
  private readonly almacenesService = inject(AlmacenesService);

  // --- ESTADO PRINCIPAL ---
  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly almacenes = signal<Almacen[]>([]);
  readonly movimientos = signal<Movimiento[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // --- FILTROS ---
  selectedArticuloId: number | null = null;
  readonly selectedAlmacenId = signal<number | null>(null);

  // Por defecto: desde hace 7 días hasta hoy
  readonly fechaDesde = signal<string>(this.defaultDesde());
  readonly fechaHasta = signal<string>(this.hoy());

  // Artículo activo (el que se usó en la última consulta)
  readonly articuloActivo = signal<ArticuloResponse | null>(null);

  // Búsqueda de artículo en el selector
  articuloSearch = '';
  readonly showArticuloDropdown = signal<boolean>(false);

  // --- PAGINACIÓN ---
  readonly currentPage = signal<number>(1);
  readonly pageSize = signal<number>(10);
  readonly sortAsc = signal<boolean>(false); // fecha descendente por defecto

  // --- COMPUTED SIGNALS ---

  readonly articulosFiltrados = computed(() => {
    const term = this.articuloSearch.toLowerCase().trim();
    if (!term) return this.articulos().slice(0, 20);
    return this.articulos()
      .filter(
        (a) =>
          a.codigo.toLowerCase().includes(term) ||
          a.descripcion.toLowerCase().includes(term)
      )
      .slice(0, 20);
  });

  readonly movimientosSorted = computed(() => {
    const list = [...this.movimientos()];
    const asc = this.sortAsc();
    return list.sort((a, b) => {
      const da = new Date(a.fecha).getTime();
      const db = new Date(b.fecha).getTime();
      return asc ? da - db : db - da;
    });
  });

  readonly totalMovimientos = computed(() => this.movimientosSorted().length);

  readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.totalMovimientos() / this.pageSize()))
  );

  readonly movimientosPaginados = computed(() => {
    const page = Math.min(this.currentPage(), this.totalPages());
    const size = this.pageSize();
    const start = (page - 1) * size;
    return this.movimientosSorted().slice(start, start + size);
  });

  readonly pageNumbers = computed(() =>
    Array.from({ length: this.totalPages() }, (_, i) => i + 1)
  );

  // Totales de la consulta actual
  readonly totalEntradas = computed(() =>
    this.movimientos()
      .filter((m) => m.tipo === 'ENTRADA' || m.tipo === 'AJUSTE_POSITIVO')
      .reduce((acc, m) => acc + (Number(m.cantidad) || 0), 0)
  );
  readonly totalSalidas = computed(() =>
    this.movimientos()
      .filter((m) => m.tipo === 'SALIDA' || m.tipo === 'AJUSTE_NEGATIVO')
      .reduce((acc, m) => acc + (Number(m.cantidad) || 0), 0)
  );
  readonly saldoFinal = computed(() => {
    const list = this.movimientosSorted();
    if (list.length === 0) return null;
    return list[0].saldoResultante ?? null;
  });

  ngOnInit(): void {
    this.cargarCatalogos();
  }

  cargarCatalogos(): void {
    this.articulosService.getArticulos().subscribe({
      next: (arts) => this.articulos.set(arts),
      error: (err) => console.warn('No se pudo cargar artículos:', err),
    });
    this.almacenesService.getAlmacenes().subscribe({
      next: (alms) => this.almacenes.set(alms.filter((a) => a.activo)),
      error: (err) => console.warn('No se pudo cargar almacenes:', err),
    });
  }

  consultar(): void {
    if (!this.selectedArticuloId) {
      alert('Selecciona un artículo para consultar el Kardex.');
      return;
    }

    const desde = this.fechaDesde();
    const hasta = this.fechaHasta();
    if (!desde || !hasta) {
      alert('Selecciona el rango de fechas (Desde / Hasta).');
      return;
    }

    this.loading.set(true);
    this.errorMessage.set(null);
    this.movimientos.set([]);
    this.currentPage.set(1);

    // Capturar artículo activo para la cabecera
    const art = this.articulos().find((a) => a.id === Number(this.selectedArticuloId));
    this.articuloActivo.set(art ?? null);

    const filtros: KardexFiltros = {
      articuloId: Number(this.selectedArticuloId),
      almacenId: this.selectedAlmacenId() ?? undefined,
      desde,
      hasta,
    };

    this.movimientosService.getMovimientos(filtros).subscribe({
      next: (movs) => {
        this.movimientos.set(movs);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al consultar Kardex:', err);
        this.errorMessage.set('No se pudo obtener el Kardex. Verifica los filtros y tu conexión.');
        this.loading.set(false);
      },
    });
  }

  // --- AUTOCOMPLETE ARTÍCULO ---

  onArticuloSearchChange(): void {
    this.showArticuloDropdown.set(true);
  }

  seleccionarArticulo(art: ArticuloResponse): void {
    this.selectedArticuloId = art.id ?? null;
    this.articuloSearch = `[${art.codigo}] ${art.descripcion}`;
    this.showArticuloDropdown.set(false);
  }

  limpiarArticulo(): void {
    this.selectedArticuloId = null;
    this.articuloSearch = '';
    this.articuloActivo.set(null);
    this.movimientos.set([]);
    this.showArticuloDropdown.set(false);
  }

  // --- PAGINACIÓN / ORDEN ---

  cambiarPagina(p: number): void {
    if (p >= 1 && p <= this.totalPages()) {
      this.currentPage.set(p);
    }
  }

  cambiarPageSize(size: number): void {
    this.pageSize.set(Number(size));
    this.currentPage.set(1);
  }

  toggleFechaSort(): void {
    this.sortAsc.update((v) => !v);
  }

  // --- HELPERS VISUALES ---

  getBadgeTipo(tipo: TipoMovimiento): { label: string; css: string } {
    switch (tipo) {
      case 'ENTRADA':
        return { label: 'Entrada', css: 'bg-emerald-50 text-emerald-700 border-emerald-200' };
      case 'SALIDA':
        return { label: 'Salida', css: 'bg-rose-50 text-rose-700 border-rose-200' };
      case 'AJUSTE_POSITIVO':
        return { label: 'Ajuste +', css: 'bg-sky-50 text-sky-700 border-sky-200' };
      case 'AJUSTE_NEGATIVO':
        return { label: 'Ajuste -', css: 'bg-amber-50 text-amber-700 border-amber-200' };
      default:
        return { label: tipo, css: 'bg-slate-50 text-slate-700 border-slate-200' };
    }
  }

  isEntrada(tipo: TipoMovimiento): boolean {
    return tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO';
  }

  isSalida(tipo: TipoMovimiento): boolean {
    return tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO';
  }

  // --- HELPERS FECHA ---

  private hoy(): string {
    return new Date().toISOString().substring(0, 10);
  }

  private defaultDesde(): string {
    const d = new Date();
    d.setDate(d.getDate() - 30);
    return d.toISOString().substring(0, 10);
  }
}
