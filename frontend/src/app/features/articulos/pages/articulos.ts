import { CommonModule } from '@angular/common';
import {
  Component,
  computed,
  ElementRef,
  inject,
  OnDestroy,
  OnInit,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import {
  ArticuloFiltros,
  ArticuloResponse,
  ClasificacionAbc,
  CreateArticuloRequest,
  OrigenArticulo,
  TipoArticulo,
  UpdateArticuloRequest,
} from '../../../shared/models/articulo.models';
import {
  ParametroPlanificacionResponse,
  PoliticaLote,
  POLITICAS_LOTE,
  UpdateParametroPlanificacionRequest,
} from '../../planificacion/models/planificacion.model';
import { UnidadMedidaResponse } from '../../../shared/models/unidad-medida.model';
import { ArticulosService } from '../../../core/services/articulos.service';
import { AuthService } from '../../../core/auth/auth.service';
import { HasPermissionDirective } from '../../../shared/directives/has-permission.directive';
import { UnidadesMedidaService } from '../../../core/services/unidades-medida.service';

@Component({
  selector: 'app-articulos',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule, HasPermissionDirective],
  templateUrl: './articulos.html',
})
export class Articulos implements OnInit, OnDestroy {
  private readonly articulosService = inject(ArticulosService);
  private readonly auth = inject(AuthService);
  private readonly unidadesMedidaService = inject(UnidadesMedidaService);

  readonly detalleDialog = viewChild<ElementRef<HTMLDialogElement>>('detalleDialog');
  private lastFocusedElement: HTMLElement | null = null;

  private searchDebounceTimer: ReturnType<typeof setTimeout> | null = null;

  readonly articulos = signal<ArticuloResponse[]>([]);
  readonly selectedArticulo = signal<ArticuloResponse | null>(null);
  readonly loading = signal<boolean>(false);
  readonly loadingDetalle = signal<boolean>(false);
  readonly saving = signal<boolean>(false);
  readonly calculatingAbc = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly errorDetalle = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly searchTerm = signal<string>('');
  readonly filterTipo = signal<string>('');
  readonly filterClase = signal<string>('');
  readonly filterEstado = signal<string>('');

  readonly activeTab = signal<'informacion' | 'abc' | 'parametros'>('informacion');

  readonly showModal = signal<boolean>(false);
  readonly isEditing = signal<boolean>(false);
  readonly editingId = signal<number | null>(null);

  readonly unidades = signal<UnidadMedidaResponse[]>([]);
  readonly loadingUnidades = signal<boolean>(false);
  readonly errorUnidades = signal<string | null>(null);

  readonly politicasLote = POLITICAS_LOTE;
  readonly clasesAbc: ClasificacionAbc[] = ['A', 'B', 'C'];

  formIdUnidad: number | null = null;
  formCodigo = '';
  formDescripcion = '';
  formTipo: TipoArticulo = 'MATERIA_PRIMA';
  formOrigen: OrigenArticulo = 'COMPRADO';
  formLeadTime = 1;
  formConsumoAnual = 0;
  formActivo = true;

  /** Detecta cambios sin guardar en la pestaña Parámetros para la confirmación del modal. */
  readonly hasUnsavedChanges = computed(() => {
    if (!this.editingParametros()) return false;
    const p = this.parametros();
    if (!p) return false;
    return (
      Number(this.formStockSeguridad) !== Number(p.stockSeguridad ?? 0) ||
      Number(this.formPuntoReorden) !== Number(p.puntoReorden ?? 0) ||
      Number(this.formLoteMinimo) !== Number(p.loteMinimo ?? 1) ||
      Number(this.formLoteMultiplo) !== Number(p.loteMultiplo ?? 1) ||
      this.formPoliticaLote !== (p.politicaLote ?? 'LOTE_A_LOTE')
    );
  });

  formClaseAbc: ClasificacionAbc = 'C';
  readonly savingAbc = signal<boolean>(false);

  readonly parametros = signal<ParametroPlanificacionResponse | null>(null);
  readonly loadingParametros = signal<boolean>(false);
  readonly editingParametros = signal<boolean>(false);
  readonly savingParametros = signal<boolean>(false);
  formStockSeguridad = 0;
  formPuntoReorden = 0;
  formLoteMinimo = 1;
  formLoteMultiplo = 1;
  formPoliticaLote: PoliticaLote = 'LOTE_A_LOTE';

  /** Solo estado es filtro local; q/tipo/clase vienen del backend. */
  readonly articulosFiltrados = computed(() => {
    const estado = this.filterEstado();
    if (!estado) return this.articulos();
    return this.articulos().filter(
      (item) =>
        (estado === 'ACTIVO' && item.activo) || (estado === 'INACTIVO' && !item.activo),
    );
  });

  ngOnInit(): void {
    this.cargarUnidades();
    this.cargarArticulos();
  }

  ngOnDestroy(): void {
    if (this.searchDebounceTimer) {
      clearTimeout(this.searchDebounceTimer);
    }
    const dialog = this.detalleDialog()?.nativeElement;
    if (dialog && dialog.open) {
      dialog.close();
    }
    document.body.classList.remove('overflow-hidden');
    const mainEl = document.querySelector('main');
    if (mainEl) {
      mainEl.classList.remove('overflow-hidden');
    }
  }

  private buildFiltrosApi(): ArticuloFiltros {
    const filtros: ArticuloFiltros = {};
    const q = this.searchTerm().trim();
    if (q) filtros.q = q;
    if (this.filterTipo()) filtros.tipo = this.filterTipo() as TipoArticulo;
    if (this.filterClase()) filtros.clase = this.filterClase() as ClasificacionAbc;
    return filtros;
  }

  cargarUnidades(): void {
    this.loadingUnidades.set(true);
    this.errorUnidades.set(null);
    this.unidadesMedidaService.getUnidadesMedida().subscribe({
      next: (data) => {
        this.unidades.set(data ?? []);
        this.loadingUnidades.set(false);
        if (!this.formIdUnidad && data?.length) {
          this.formIdUnidad = data[0].id;
        }
      },
      error: (err) => {
        this.errorUnidades.set(err.error?.message || 'No se pudieron cargar las unidades de medida.');
        this.loadingUnidades.set(false);
      },
    });
  }

  cargarArticulos(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.articulosService.getArticulos(this.buildFiltrosApi()).subscribe({
      next: (data) => {
        this.articulos.set(data);

        // Si el artículo seleccionado ya no aparece tras filtro/recarga → cerrar modal.
        // Nunca auto-seleccionar: el modal solo se abre por clic explícito del usuario.
        const currentSelected = this.selectedArticulo();
        if (currentSelected) {
          const stillVisible = data.find((a) => a.id === currentSelected.id);
          if (!stillVisible) {
            this.closeDetalle();
          }
        }

        this.loading.set(false);
      },
      error: (err) => {
        console.error('Error al cargar artículos:', err);
        this.errorMessage.set('No se pudo conectar con el catálogo de artículos.');
        this.loading.set(false);
      },
    });
  }

  onSearchChange(value: string): void {
    this.searchTerm.set(value);
    if (this.searchDebounceTimer) clearTimeout(this.searchDebounceTimer);
    this.searchDebounceTimer = setTimeout(() => this.cargarArticulos(), 350);
  }

  onFilterTipoChange(value: string): void {
    this.filterTipo.set(value);
    this.cargarArticulos();
  }

  onFilterClaseChange(value: string): void {
    this.filterClase.set(value);
    this.cargarArticulos();
  }

  selectArticulo(item: ArticuloResponse, event?: Event): void {
    if (!item?.id) return;

    // Guardar referencia para devolver el foco al cerrar
    if (event?.currentTarget instanceof HTMLElement) {
      this.lastFocusedElement = event.currentTarget;
    } else if (document.activeElement instanceof HTMLElement) {
      this.lastFocusedElement = document.activeElement;
    }

    this.loadingDetalle.set(true);
    this.errorDetalle.set(null);
    this.editingParametros.set(false);
    this.activeTab.set('informacion');

    // Bloquear scroll de la página y contenedor principal mientras el modal está abierto
    document.body.classList.add('overflow-hidden');
    const mainEl = document.querySelector('main');
    if (mainEl) {
      mainEl.classList.add('overflow-hidden');
    }

    // Abrir modal con elemento <dialog> nativo montado en el Top Layer del navegador
    const dialog = this.detalleDialog()?.nativeElement;
    if (dialog && !dialog.open) {
      dialog.showModal();
    }

    this.articulosService.getArticuloById(item.id).subscribe({
      next: (art) => {
        this.selectedArticulo.set(art);
        this.formClaseAbc = art.clasificacionAbc ?? 'C';
        this.loadingDetalle.set(false);
      },
      error: (err) => {
        console.error('Error al cargar detalle:', err);
        this.errorDetalle.set(err.error?.message || 'No se pudo cargar el detalle del artículo.');
        this.selectedArticulo.set(item);
        this.formClaseAbc = item.clasificacionAbc ?? 'C';
        this.loadingDetalle.set(false);
      },
    });
  }

  closeDetalle(): void {
    if (this.hasUnsavedChanges()) {
      if (!confirm('Tiene cambios sin guardar en los parámetros. ¿Desea descartarlos y cerrar?')) {
        return;
      }
    }

    const dialog = this.detalleDialog()?.nativeElement;
    if (dialog && dialog.open) {
      dialog.close();
    }
    this.selectedArticulo.set(null);
    this.errorDetalle.set(null);
    this.editingParametros.set(false);
    this.parametros.set(null);

    // Desbloquear scroll del body y del contenedor principal
    document.body.classList.remove('overflow-hidden');
    const mainEl = document.querySelector('main');
    if (mainEl) {
      mainEl.classList.remove('overflow-hidden');
    }

    // Devolver foco al elemento disparador de la fila
    if (this.lastFocusedElement) {
      this.lastFocusedElement.focus();
      this.lastFocusedElement = null;
    }
  }

  onDialogCancel(event: Event): void {
    event.preventDefault();
    this.closeDetalle();
  }

  onDialogBackdropClick(event: MouseEvent): void {
    const dialog = this.detalleDialog()?.nativeElement;
    if (!dialog) return;
    const rect = dialog.getBoundingClientRect();
    const clickedInside =
      rect.top <= event.clientY &&
      event.clientY <= rect.top + rect.height &&
      rect.left <= event.clientX &&
      event.clientX <= rect.left + rect.width;

    if (!clickedInside) {
      this.closeDetalle();
    }
  }

  setTab(tab: 'informacion' | 'abc' | 'parametros'): void {
    this.activeTab.set(tab);
    const art = this.selectedArticulo();
    if (tab === 'parametros' && art) {
      this.cargarParametros(art.id);
    }
  }

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.filterTipo.set('');
    this.filterClase.set('');
    this.filterEstado.set('');
    this.cargarArticulos();
  }

  flashSuccess(message: string): void {
    this.successMessage.set(message);
    setTimeout(() => this.successMessage.set(null), 3500);
  }

  calcularAbc(): void {
    if (!this.auth.hasPermission('ARTICULOS_EDITAR')) return;
    if (
      !confirm(
        '¿Recalcular la clasificación ABC de todos los artículos activos?\nLos artículos con ajuste manual (abcManual) no se modificarán.',
      )
    ) {
      return;
    }

    this.calculatingAbc.set(true);
    this.errorMessage.set(null);

    this.articulosService.calcularAbc().subscribe({
      next: () => {
        this.calculatingAbc.set(false);
        this.flashSuccess('Clasificación ABC recalculada correctamente.');
        this.cargarArticulos();
      },
      error: (err) => {
        console.error('Error al calcular ABC:', err);
        this.calculatingAbc.set(false);
        this.errorMessage.set(
          err.error?.message || 'No se pudo recalcular la clasificación ABC.',
        );
      },
    });
  }

  guardarClaseAbc(): void {
    if (!this.auth.hasPermission('ARTICULOS_EDITAR')) return;
    const art = this.selectedArticulo();
    if (!art) return;

    this.savingAbc.set(true);
    this.articulosService.updateClaseAbc(art.id, this.formClaseAbc).subscribe({
      next: (actualizado) => {
        this.savingAbc.set(false);
        this.selectedArticulo.set(actualizado);
        this.formClaseAbc = actualizado.clasificacionAbc ?? this.formClaseAbc;
        this.flashSuccess(
          `Clase ABC de ${actualizado.codigo} actualizada a ${actualizado.clasificacionAbc}.`,
        );
        this.cargarArticulos();
      },
      error: (err) => {
        console.error('Error al actualizar clase ABC:', err);
        alert(err.error?.message || 'No se pudo actualizar la clase ABC.');
        this.savingAbc.set(false);
      },
    });
  }

  cargarParametros(articuloId: number): void {
    this.loadingParametros.set(true);
    this.parametros.set(null);

    this.articulosService.getParametrosPlanificacion(articuloId).subscribe({
      next: (data) => {
        this.parametros.set(data);
        this.formStockSeguridad = Number(data.stockSeguridad ?? 0);
        this.formPuntoReorden = Number(data.puntoReorden ?? 0);
        this.formLoteMinimo = Number(data.loteMinimo ?? 1);
        this.formLoteMultiplo = Number(data.loteMultiplo ?? 1);
        this.formPoliticaLote = data.politicaLote ?? 'LOTE_A_LOTE';
        this.loadingParametros.set(false);
      },
      error: (err) => {
        console.error('Error al cargar parámetros:', err);
        this.loadingParametros.set(false);
        this.parametros.set(null);
      },
    });
  }

  iniciarEdicionParametros(): void {
    if (!this.auth.hasPermission('ARTICULOS_EDITAR')) return;
    const p = this.parametros();
    if (p) {
      this.formStockSeguridad = Number(p.stockSeguridad ?? 0);
      this.formPuntoReorden = Number(p.puntoReorden ?? 0);
      this.formLoteMinimo = Number(p.loteMinimo ?? 1);
      this.formLoteMultiplo = Number(p.loteMultiplo ?? 1);
      this.formPoliticaLote = p.politicaLote ?? 'LOTE_A_LOTE';
    }
    this.editingParametros.set(true);
  }

  cancelarEdicionParametros(): void {
    this.editingParametros.set(false);
    const p = this.parametros();
    if (p) {
      this.formStockSeguridad = Number(p.stockSeguridad ?? 0);
      this.formPuntoReorden = Number(p.puntoReorden ?? 0);
      this.formLoteMinimo = Number(p.loteMinimo ?? 1);
      this.formLoteMultiplo = Number(p.loteMultiplo ?? 1);
      this.formPoliticaLote = p.politicaLote ?? 'LOTE_A_LOTE';
    }
  }

  guardarParametros(): void {
    if (!this.auth.hasPermission('ARTICULOS_EDITAR')) return;
    const art = this.selectedArticulo();
    if (!art) return;

    if (this.formLoteMinimo <= 0 || this.formLoteMultiplo <= 0) {
      alert('Lote mínimo y lote múltiplo deben ser mayores a 0.');
      return;
    }

    const payload: UpdateParametroPlanificacionRequest = {
      stockSeguridad: Math.max(0, Number(this.formStockSeguridad)),
      puntoReorden: Math.max(0, Number(this.formPuntoReorden)),
      loteMinimo: Math.max(0.0001, Number(this.formLoteMinimo)),
      loteMultiplo: Math.max(0.0001, Number(this.formLoteMultiplo)),
      politicaLote: this.formPoliticaLote,
    };

    this.savingParametros.set(true);
    this.articulosService.updateParametrosPlanificacion(art.id, payload).subscribe({
      next: (data) => {
        this.parametros.set(data);
        this.editingParametros.set(false);
        this.savingParametros.set(false);
        this.flashSuccess('Parámetros de planificación guardados.');
      },
      error: (err) => {
        console.error('Error al guardar parámetros:', err);
        alert(err.error?.message || 'No se pudieron guardar los parámetros.');
        this.savingParametros.set(false);
      },
    });
  }

  formatPolitica(politica: PoliticaLote | string | null | undefined): string {
    const found = this.politicasLote.find((p) => p.value === politica);
    return found?.label ?? politica ?? '—';
  }

  abrirModalCrear(): void {
    if (!this.auth.hasPermission('ARTICULOS_CREAR')) return;
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formIdUnidad = this.unidades()[0]?.id ?? null;
    this.formCodigo = '';
    this.formDescripcion = '';
    this.formTipo = 'MATERIA_PRIMA';
    this.formOrigen = 'COMPRADO';
    this.formLeadTime = 1;
    this.formConsumoAnual = 0;
    this.formActivo = true;
    this.showModal.set(true);
  }

  abrirModalEditar(art: ArticuloResponse): void {
    if (!this.auth.hasPermission('ARTICULOS_EDITAR')) return;
    const dialog = this.detalleDialog()?.nativeElement;
    if (dialog && dialog.open) {
      dialog.close();
    }
    this.isEditing.set(true);
    this.editingId.set(art.id);
    this.formIdUnidad = art.idUnidad || this.unidades()[0]?.id || null;
    this.formCodigo = art.codigo;
    this.formDescripcion = art.descripcion;
    this.formTipo = art.tipo;
    this.formOrigen =
      art.origen ||
      (art.tipo === 'PRODUCTO_TERMINADO' || art.tipo === 'SUBENSAMBLE' ? 'FABRICADO' : 'COMPRADO');
    this.formLeadTime = art.leadTime ?? 1;
    this.formConsumoAnual = art.consumoAnual ?? 0;
    this.formActivo = art.activo;
    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  onTipoChange(): void {
    if (this.formTipo === 'PRODUCTO_TERMINADO' || this.formTipo === 'SUBENSAMBLE') {
      this.formOrigen = 'FABRICADO';
    } else {
      this.formOrigen = 'COMPRADO';
    }
  }

  guardarArticulo(): void {
    const permisoRequerido = this.isEditing() ? 'ARTICULOS_EDITAR' : 'ARTICULOS_CREAR';
    if (!this.auth.hasPermission(permisoRequerido)) return;
    const codigo = this.formCodigo.trim().toUpperCase();
    const descripcion = this.formDescripcion.trim();

    if (!codigo || !descripcion) {
      alert('Por favor ingrese el código y la descripción del artículo.');
      return;
    }
    if (this.formIdUnidad == null) {
      alert('Seleccione una unidad de medida.');
      return;
    }

    this.saving.set(true);

    if (this.isEditing() && this.editingId()) {
      const updatePayload: UpdateArticuloRequest = {
        idUnidad: Number(this.formIdUnidad),
        codigo,
        descripcion,
        tipo: this.formTipo,
        origen: this.formOrigen,
        leadTime: Math.max(0, Number(this.formLeadTime)),
        activo: this.formActivo,
        consumoAnual: Math.max(0, Number(this.formConsumoAnual)),
      };

      this.articulosService.updateArticulo(this.editingId()!, updatePayload).subscribe({
        next: (actualizado) => {
          this.saving.set(false);
          this.cerrarModal();
          this.selectedArticulo.set(actualizado);
          this.flashSuccess(`Artículo ${actualizado.codigo} actualizado.`);
          this.cargarArticulos();
        },
        error: (err) => {
          console.error('Error al actualizar artículo:', err);
          alert(
            'Error al actualizar: ' +
              (err.error?.message || 'Verifique los datos e intente nuevamente.'),
          );
          this.saving.set(false);
        },
      });
    } else {
      const createPayload: CreateArticuloRequest = {
        idUnidad: Number(this.formIdUnidad),
        codigo,
        descripcion,
        tipo: this.formTipo,
        origen: this.formOrigen,
        leadTime: Math.max(0, Number(this.formLeadTime)),
        consumoAnual: Math.max(0, Number(this.formConsumoAnual)),
      };

      this.articulosService.createArticulo(createPayload).subscribe({
        next: (creado) => {
          this.saving.set(false);
          this.cerrarModal();
          this.selectedArticulo.set(creado);
          this.flashSuccess(`Artículo ${creado.codigo} creado.`);
          this.cargarArticulos();
        },
        error: (err) => {
          console.error('Error al crear artículo:', err);
          alert(
            'Error al registrar: ' +
              (err.error?.message || 'Verifique que el código no esté duplicado.'),
          );
          this.saving.set(false);
        },
      });
    }
  }

  toggleEstado(art: ArticuloResponse): void {
    const nuevoEstado = !art.activo;
    // Desactivar usa DELETE (DESACTIVAR); reactivar usa PUT (EDITAR) en el backend.
    if (!this.auth.hasPermission(nuevoEstado ? 'ARTICULOS_EDITAR' : 'ARTICULOS_DESACTIVAR')) return;
    const accion = nuevoEstado ? 'activar' : 'desactivar';

    if (!confirm(`¿Está seguro de que desea ${accion} el artículo "${art.codigo}"?`)) {
      return;
    }

    if (!nuevoEstado) {
      this.articulosService.disableArticulo(art.id).subscribe({
        next: () => {
          this.flashSuccess(`Artículo ${art.codigo} desactivado.`);
          this.cargarArticulos();
        },
        error: (err) => {
          console.error('Error al desactivar:', err);
          alert(
            'No se pudo desactivar el artículo: ' + (err.error?.message || 'Error del servidor.'),
          );
        },
      });
    } else {
      const updatePayload: UpdateArticuloRequest = {
        idUnidad: art.idUnidad,
        codigo: art.codigo,
        descripcion: art.descripcion,
        tipo: art.tipo,
        origen: art.origen,
        leadTime: art.leadTime,
        activo: true,
        consumoAnual: art.consumoAnual,
      };

      this.articulosService.updateArticulo(art.id, updatePayload).subscribe({
        next: (actualizado) => {
          this.selectedArticulo.set(actualizado);
          this.flashSuccess(`Artículo ${actualizado.codigo} reactivado.`);
          this.cargarArticulos();
        },
        error: (err) => {
          console.error('Error al reactivar:', err);
          alert(
            'No se pudo reactivar el artículo: ' + (err.error?.message || 'Error del servidor.'),
          );
        },
      });
    }
  }

  getBadgeTipoClass(tipo: TipoArticulo | string): string {
    switch (tipo?.toUpperCase()) {
      case 'MATERIA_PRIMA':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      case 'COMPONENTE':
        return 'bg-purple-50 text-purple-700 border-purple-200';
      case 'PRODUCTO_TERMINADO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'SUBENSAMBLE':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      default:
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  formatTipoLabel(tipo: TipoArticulo | string): string {
    switch (tipo?.toUpperCase()) {
      case 'MATERIA_PRIMA':
        return 'Materia prima';
      case 'COMPONENTE':
        return 'Componente';
      case 'PRODUCTO_TERMINADO':
        return 'Producto terminado';
      case 'SUBENSAMBLE':
        return 'Subensamble';
      default:
        return tipo || 'General';
    }
  }

  getBadgeAbcClass(clase: ClasificacionAbc | string | null): string {
    switch (clase) {
      case 'A':
        return 'bg-rose-50 text-rose-700 border-rose-200 font-bold';
      case 'B':
        return 'bg-amber-50 text-amber-700 border-amber-200 font-semibold';
      case 'C':
        return 'bg-blue-50 text-blue-700 border-blue-200 font-medium';
      default:
        return 'bg-slate-50 text-slate-400 border-slate-200';
    }
  }
}
