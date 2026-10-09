import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { Almacen } from '../../../shared/models/almacen.model';
import { Articulo } from '../../../shared/models/articulo.models';
import {
  CreateMovimientoDto,
  MOTIVOS_DEFAULT,
  Movimiento,
  TipoMovimiento,
} from '../../../shared/models/movimiento.model';
import { AlmacenesService } from '../../almacenes/services/almacenes.service';
import { ArticulosService } from '../../articulos/services/articulos.service';
import { MovimientosService } from '../services/movimientos.service';

@Component({
  selector: 'app-movimientos',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './movimientos.html',
})
export class Movimientos implements OnInit {
  private readonly movimientosService = inject(MovimientosService);
  private readonly articulosService = inject(ArticulosService);
  private readonly almacenesService = inject(AlmacenesService);

  // Estados principales
  readonly movimientos = signal<Movimiento[]>([]);
  readonly articulos = signal<Articulo[]>([]);
  readonly almacenes = signal<Almacen[]>([]);
  readonly selectedMovimiento = signal<Movimiento | null>(null);
  readonly selectedIds = signal<Set<number>>(new Set<number>());

  readonly loading = signal<boolean>(false);
  readonly saving = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  // Filtros reactivos - Fila 1 y 2
  readonly searchTerm = signal<string>('');
  readonly filterArticulo = signal<number | null>(null);
  readonly filterAlmacen = signal<number | null>(null);
  readonly filterTipo = signal<string>('');
  readonly filterUsuario = signal<string>('');
  readonly filterMotivo = signal<string>('');
  readonly filterDesde = signal<string>('');
  readonly filterHasta = signal<string>('');

  // Paginación
  readonly currentPage = signal<number>(1);
  readonly pageSize = signal<number>(10);

  // Modal de registro rápido
  readonly showModal = signal<boolean>(false);
  readonly modalTipo = signal<TipoMovimiento>('ENTRADA');

  // Formulario de registro
  formIdArticulo: number | null = null;
  formIdAlmacen: number | null = null;
  formIdUbicacion: number | null = null;
  formCantidad = 100;
  formMotivo = 'Compra de materiales';
  formReferenciaDocumento = '';

  readonly stockDisponible = signal<number | null>(null);
  readonly checkingStock = signal<boolean>(false);

  readonly motivosCatalogo = MOTIVOS_DEFAULT;

  // --- FILTROS Y COMPUTED SIGNALS ---

  readonly usuariosDisponibles = computed(() => {
    const set = new Set<string>();
    for (const m of this.movimientos()) {
      if (m.emailUsuario && m.emailUsuario.trim()) {
        set.add(m.emailUsuario.trim());
      }
    }
    return Array.from(set).sort();
  });

  readonly movimientosFiltrados = computed(() => {
    const search = this.searchTerm().toLowerCase().trim();
    const idArt = this.filterArticulo();
    const idAlm = this.filterAlmacen();
    const tipo = this.filterTipo();
    const usuario = this.filterUsuario();
    const motivo = this.filterMotivo();
    const desde = this.filterDesde();
    const hasta = this.filterHasta();

    return this.movimientos().filter((m) => {
      // Búsqueda por texto (código, artículo, documento, motivo)
      const matchSearch =
        !search ||
        m.codigoArticulo.toLowerCase().includes(search) ||
        m.descripcionArticulo.toLowerCase().includes(search) ||
        (m.nombreAlmacen && m.nombreAlmacen.toLowerCase().includes(search)) ||
        (m.motivo && m.motivo.toLowerCase().includes(search)) ||
        (m.documentoReferencia && m.documentoReferencia.toLowerCase().includes(search));

      const matchArt = idArt == null || m.idArticulo === Number(idArt);
      const matchAlm = idAlm == null || m.idAlmacen === Number(idAlm);
      const matchTipo = !tipo || m.tipo === tipo;
      const matchUsuario = !usuario || m.emailUsuario === usuario;
      const matchMotivo = !motivo || (m.motivo && m.motivo.toLowerCase().includes(motivo.toLowerCase()));

      // Rango de fechas
      let matchFecha = true;
      if (desde && m.fecha) {
        matchFecha = matchFecha && m.fecha >= desde;
      }
      if (hasta && m.fecha) {
        matchFecha = matchFecha && m.fecha.substring(0, 10) <= hasta;
      }

      return matchSearch && matchArt && matchAlm && matchTipo && matchUsuario && matchMotivo && matchFecha;
    });
  });

  readonly totalPages = computed(() => {
    const total = this.movimientosFiltrados().length;
    const size = this.pageSize();
    return Math.max(1, Math.ceil(total / size));
  });

  readonly movimientosPaginados = computed(() => {
    const items = this.movimientosFiltrados();
    const page = Math.min(this.currentPage(), this.totalPages());
    const size = this.pageSize();
    const start = (page - 1) * size;
    return items.slice(start, start + size);
  });

  // --- MÉTRICAS COMPUTADAS PARA LA COLUMNA DERECHA ---

  readonly totalEntradas = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'ENTRADA')
      .reduce((acc, curr) => acc + (Number(curr.cantidad) || 0), 0);
  });

  readonly totalSalidas = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'SALIDA')
      .reduce((acc, curr) => acc + (Number(curr.cantidad) || 0), 0);
  });

  readonly totalAjustesPositivos = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'AJUSTE_POSITIVO')
      .reduce((acc, curr) => acc + (Number(curr.cantidad) || 0), 0);
  });

  readonly totalAjustesNegativos = computed(() => {
    return this.movimientos()
      .filter((m) => m.tipo === 'AJUSTE_NEGATIVO')
      .reduce((acc, curr) => acc + (Number(curr.cantidad) || 0), 0);
  });

  readonly ultimosMovimientos = computed(() => {
    // Tomar los 5 más recientes
    return [...this.movimientos()]
      .sort((a, b) => new Date(b.fecha).getTime() - new Date(a.fecha).getTime())
      .slice(0, 5);
  });

  ngOnInit(): void {
    this.cargarDatos();
  }

  /**
   * Carga en paralelo movimientos, artículos y almacenes
   */
  cargarDatos(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    // 1. Movimientos
    this.movimientosService.getMovimientos().subscribe({
      next: (movs) => {
        const enriquecidos = movs.map((m) => this.normalizarMovimiento(m));
        this.movimientos.set(enriquecidos);
        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar movimientos:', err);
        this.errorMessage.set('No se pudo conectar con el servicio de movimientos.');
        this.loading.set(false);
      },
    });

    // 2. Artículos para selectores
    this.articulosService.getArticulos().subscribe({
      next: (arts) => {
        this.articulos.set(arts);
        if (arts.length > 0 && !this.formIdArticulo) {
          this.formIdArticulo = arts[0].id ?? null;
        }
      },
    });

    // 3. Almacenes para selectores
    this.almacenesService.getAlmacenes().subscribe({
      next: (alms) => {
        this.almacenes.set(alms);
        if (alms.length > 0 && !this.formIdAlmacen) {
          this.formIdAlmacen = alms[0].id ?? null;
        }
      },
    });
  }

  // --- REGISTRO RÁPIDO VÍA MODAL ---

  abrirModal(tipo: TipoMovimiento): void {
    // Regla 2: literales exactos del Enum en Java ('ENTRADA' | 'SALIDA' | 'AJUSTE_POSITIVO' | 'AJUSTE_NEGATIVO')
    this.modalTipo.set(tipo);

    // Preseleccionar motivo coherente y cantidad base positiva
    if (tipo === 'ENTRADA') {
      this.formMotivo = 'Compra de materiales';
      this.formReferenciaDocumento = 'OC-' + Math.floor(1000 + Math.random() * 9000);
      this.formCantidad = 100;
    } else if (tipo === 'SALIDA') {
      this.formMotivo = 'Consumo en producción';
      this.formReferenciaDocumento = 'OP-' + Math.floor(100 + Math.random() * 900);
      this.formCantidad = 25;
    } else if (tipo === 'AJUSTE_POSITIVO') {
      this.formMotivo = 'Inventario físico sobrante';
      this.formReferenciaDocumento = 'AJ-POS-' + Math.floor(10 + Math.random() * 90);
      this.formCantidad = 10;
    } else {
      this.formMotivo = 'Merma o daño de material';
      this.formReferenciaDocumento = 'AJ-NEG-' + Math.floor(10 + Math.random() * 90);
      this.formCantidad = 5;
    }

    if (!this.formIdArticulo && this.articulos().length > 0) {
      this.formIdArticulo = this.articulos()[0].id ?? null;
    }
    if (!this.formIdAlmacen && this.almacenes().length > 0) {
      this.formIdAlmacen = this.almacenes()[0].id ?? null;
    }
    this.formIdUbicacion = null;

    this.showModal.set(true);
    this.actualizarStockDisponible();
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  /**
   * Consulta el stock disponible en tiempo real para el artículo y almacén seleccionados
   */
  actualizarStockDisponible(): void {
    if (!this.formIdArticulo || !this.formIdAlmacen) {
      this.stockDisponible.set(null);
      return;
    }

    this.checkingStock.set(true);
    this.movimientosService
      .getSaldos(Number(this.formIdArticulo), Number(this.formIdAlmacen))
      .subscribe({
        next: (saldos) => {
          this.checkingStock.set(false);
          if (saldos && saldos.length > 0) {
            const encontrado = saldos.find(
              (s) =>
                Number(s.idArticulo) === Number(this.formIdArticulo) &&
                Number(s.idAlmacen) === Number(this.formIdAlmacen)
            ) || saldos[0];
            this.stockDisponible.set(Number(encontrado.cantidadDisponible) || 0);
          } else {
            this.stockDisponible.set(0);
          }
        },
        error: (err) => {
          console.warn('No se pudo verificar el stock disponible:', err);
          this.checkingStock.set(false);
          this.stockDisponible.set(null);
        },
      });
  }

  guardarMovimiento(): void {
    if (!this.formIdArticulo) {
      alert('Seleccione un artículo válido.');
      return;
    }
    if (!this.formIdAlmacen) {
      alert('Seleccione un almacén válido.');
      return;
    }

    // Regla 1: La 'cantidad' SIEMPRE debe ser positiva y mayor a 0 (Math.abs >= 0.0001)
    const cantidadAbs = Math.abs(Number(this.formCantidad));
    if (isNaN(cantidadAbs) || cantidadAbs < 0.0001) {
      alert('La cantidad debe ser un valor numérico positivo mayor o igual a 0.0001.');
      return;
    }

    if (!this.formMotivo || !this.formMotivo.trim()) {
      alert('Ingrese el motivo del movimiento.');
      return;
    }

    const tipo = this.modalTipo();

    // Regla 4: Para 'SALIDA' y 'AJUSTE_NEGATIVO', validar que la cantidad no supere el stock disponible
    if (tipo === 'SALIDA' || tipo === 'AJUSTE_NEGATIVO') {
      const stock = this.stockDisponible();
      if (stock !== null && cantidadAbs > stock) {
        alert(
          `Stock insuficiente para movimiento de ${this.formatTipoLabel(tipo)}.\n` +
          `Cantidad solicitada: ${cantidadAbs}\n` +
          `Stock disponible en almacén: ${stock}\n\n` +
          `Ajuste la cantidad antes de registrar.`
        );
        return;
      }
    }

    this.saving.set(true);

    const doc = this.formReferenciaDocumento ? this.formReferenciaDocumento.trim() : '';
    const motivoFinal = (this.formMotivo.trim() + (doc ? ` (Doc: ${doc})` : '')).substring(0, 255);

    // Estructura exacta requerida para CreateMovimientoRequest
    const dto: CreateMovimientoDto = {
      idArticulo: Number(this.formIdArticulo),
      idAlmacen: Number(this.formIdAlmacen),
      idUbicacion: this.formIdUbicacion ? Number(this.formIdUbicacion) : null,
      tipo: tipo, // 'ENTRADA' | 'SALIDA' | 'AJUSTE_POSITIVO' | 'AJUSTE_NEGATIVO'
      cantidad: cantidadAbs,
      motivo: motivoFinal,
    };

    this.movimientosService.registrarMovimiento(dto).subscribe({
      next: (nuevoMov) => {
        this.saving.set(false);
        this.cerrarModal();

        // Enriquecer y agregar al estado
        const normalizado = this.normalizarMovimiento(nuevoMov);
        this.movimientos.update((prev) => [normalizado, ...prev]);
        this.selectedMovimiento.set(normalizado);

        alert(`¡Movimiento de ${this.formatTipoLabel(tipo)} registrado con éxito!`);
      },
      error: (err) => {
        console.error('Error al registrar movimiento:', err);
        this.saving.set(false);

        // Manejo específico de error 409 Conflict
        if (err.status === 409) {
          const backendMsg =
            err.error?.message ||
            'Stock insuficiente o conflicto con el estado del artículo o almacén.';
          alert(`Error de inventario (409 Conflicto):\n${backendMsg}`);
        } else if (err.status === 400) {
          const detail =
            err.error?.message ||
            (err.error?.errors ? JSON.stringify(err.error.errors) : 'Parámetros inválidos');
          alert(`Error de validación (400 Bad Request):\n${detail}`);
        } else {
          const msg = err.error?.message || 'Error en el servidor al registrar el movimiento.';
          alert(`No se pudo registrar el movimiento: ${msg}`);
        }
      },
    });
  }

  // --- ACCIONES DE FILTRO Y PAGINACIÓN ---

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.filterArticulo.set(null);
    this.filterAlmacen.set(null);
    this.filterTipo.set('');
    this.filterUsuario.set('');
    this.filterMotivo.set('');
    this.filterDesde.set('');
    this.filterHasta.set('');
    this.currentPage.set(1);
  }

  aplicarBusqueda(): void {
    this.currentPage.set(1);
  }

  cambiarPagina(nuevaPagina: number): void {
    if (nuevaPagina >= 1 && nuevaPagina <= this.totalPages()) {
      this.currentPage.set(nuevaPagina);
    }
  }

  onPageSizeChange(newSize: number): void {
    this.pageSize.set(Number(newSize));
    this.currentPage.set(1);
  }

  verDetalle(m: Movimiento): void {
    this.selectedMovimiento.set(m);
  }

  closeDetalleModal(): void {
    this.selectedMovimiento.set(null);
  }

  // --- SELECCIÓN MÚLTIPLE ---

  isSelected(id: number | undefined): boolean {
    if (!id) return false;
    return this.selectedIds().has(id);
  }

  toggleSelect(id: number | undefined): void {
    if (!id) return;
    const current = new Set(this.selectedIds());
    if (current.has(id)) {
      current.delete(id);
    } else {
      current.add(id);
    }
    this.selectedIds.set(current);
  }

  isAllSelected(): boolean {
    const list = this.movimientosPaginados();
    if (list.length === 0) return false;
    return list.every((m) => m.id && this.selectedIds().has(m.id));
  }

  toggleSelectAll(): void {
    const list = this.movimientosPaginados();
    const current = new Set(this.selectedIds());
    const allSelected = this.isAllSelected();

    if (allSelected) {
      list.forEach((m) => {
        if (m.id) current.delete(m.id);
      });
    } else {
      list.forEach((m) => {
        if (m.id) current.add(m.id);
      });
    }
    this.selectedIds.set(current);
  }

  // --- HELPERS VISUALES ---

  getBadgeTipoClass(tipo: TipoMovimiento | string): string {
    switch (tipo) {
      case 'ENTRADA':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'SALIDA':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'AJUSTE_POSITIVO':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'AJUSTE_NEGATIVO':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  formatTipoLabel(tipo: TipoMovimiento | string): string {
    switch (tipo) {
      case 'ENTRADA':
        return 'Entrada';
      case 'SALIDA':
        return 'Salida';
      case 'AJUSTE_POSITIVO':
        return 'Ajuste +';
      case 'AJUSTE_NEGATIVO':
        return 'Ajuste -';
      default:
        return tipo;
    }
  }

  getCantidadClass(tipo: TipoMovimiento | string): string {
    switch (tipo) {
      case 'ENTRADA':
        return 'text-emerald-600 font-semibold';
      case 'SALIDA':
        return 'text-rose-600 font-semibold';
      case 'AJUSTE_POSITIVO':
        return 'text-blue-600 font-semibold';
      case 'AJUSTE_NEGATIVO':
        return 'text-amber-600 font-semibold';
      default:
        return 'text-slate-700 font-semibold';
    }
  }

  formatCantidad(m: Movimiento): string {
    const signo = m.tipo === 'SALIDA' || m.tipo === 'AJUSTE_NEGATIVO' ? '-' : '+';
    const unidad = m.unidadMedida || 'u';
    return `${signo}${m.cantidad} ${unidad}`;
  }

  private normalizarMovimiento(m: Movimiento): Movimiento {
    // Si viene referencia de documento dentro del texto de motivo, extraerlo para visualización
    let doc = m.documentoReferencia;
    if (!doc && m.motivo && m.motivo.includes('Doc:')) {
      const match = m.motivo.match(/Doc:\s*([^)]+)/);
      if (match) doc = match[1]?.trim();
    }

    return {
      ...m,
      documentoReferencia: doc,
    };
  }
}
