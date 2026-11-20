import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  OnDestroy,
  OnInit,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { SelectModule } from 'primeng/select';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import {
  ArticuloResponse,
  ClasificacionAbc,
  TipoArticulo,
} from '@shared/models/articulo.models';
import { UnidadMedidaResponse } from '@shared/models/unidad-medida.model';
import { UnidadesMedidaService } from '../../unidades-medida/services/unidades-medida.service';
import { ArticuloDetalleDialog } from '../components/articulo-detalle-dialog';
import { ArticuloFormDialog } from '../components/articulo-form-dialog';
import { ArticulosTabla } from '../components/articulos-tabla';
import { CalcularAbcDialog } from '../components/calcular-abc-dialog';
import { ClaseAbcDialog } from '../components/clase-abc-dialog';
import { UnidadMedidaDialog } from '../components/unidad-medida-dialog';
import { ArticulosService } from '../services/articulos.service';
import { ArticulosStore, CampoOrdenacion } from '../services/articulos.store';
import { TIPO_ARTICULO_LABELS } from '../utils/articulo-labels';

@Component({
  selector: 'app-articulos-page',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    RouterModule,
    SelectModule,
    TooltipModule,
    ArticulosTabla,
    ArticuloFormDialog,
    UnidadMedidaDialog,
    ArticuloDetalleDialog,
    ClaseAbcDialog,
    CalcularAbcDialog,
  ],
  templateUrl: './articulos.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticulosPage implements OnInit, OnDestroy {
  readonly store = inject(ArticulosStore);
  private readonly articulosService = inject(ArticulosService);
  private readonly unidadesMedidaService = inject(UnidadesMedidaService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  private searchDebounceTimer: ReturnType<typeof setTimeout> | null = null;

  // Permisos de usuario
  readonly canConsultar = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_CONSULTAR));
  readonly canCrear = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_CREAR));
  readonly canEditar = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_EDITAR));
  readonly canDesactivar = computed(() => this.auth.hasPermission(Permissions.ARTICULOS_DESACTIVAR));
  readonly canBomConsultar = computed(() => this.auth.hasPermission(Permissions.BOM_CONSULTAR));

  // Estado del buscador local (con debounce)
  readonly searchTerm = signal<string>('');

  // Unidades de medida para formulario
  readonly unidades = signal<UnidadMedidaResponse[]>([]);

  // Modales
  readonly showFormModal = signal<boolean>(false);
  readonly formArticuloSeleccionado = signal<ArticuloResponse | null>(null);

  readonly showUnidadModal = signal<boolean>(false);

  readonly showDetalleModal = signal<boolean>(false);
  readonly detalleArticulo = signal<ArticuloResponse | null>(null);
  readonly detalleTabInicial = signal<'general' | 'planificacion' | 'donde-se-usa'>('general');

  readonly showClaseAbcModal = signal<boolean>(false);
  readonly claseAbcArticulo = signal<ArticuloResponse | null>(null);

  readonly showCalcularAbcModal = signal<boolean>(false);

  // Opciones de filtros
  readonly tipoOpciones = [
    { value: '', label: 'Todos los tipos' },
    { value: 'PRODUCTO_TERMINADO', label: TIPO_ARTICULO_LABELS.PRODUCTO_TERMINADO.label },
    { value: 'SUBENSAMBLE', label: TIPO_ARTICULO_LABELS.SUBENSAMBLE.label },
    { value: 'COMPONENTE', label: TIPO_ARTICULO_LABELS.COMPONENTE.label },
    { value: 'MATERIA_PRIMA', label: TIPO_ARTICULO_LABELS.MATERIA_PRIMA.label },
  ];

  readonly claseOpciones = [
    { value: '', label: 'Todas las clases' },
    { value: 'A', label: 'Clase A' },
    { value: 'B', label: 'Clase B' },
    { value: 'C', label: 'Clase C' },
  ];

  readonly estadoOpciones = [
    { value: 'TODOS', label: 'Todos los estados' },
    { value: 'ACTIVOS', label: 'Activo' },
    { value: 'INACTIVOS', label: 'Inactivo' },
  ];

  ngOnInit(): void {
    this.store.cargar();
    this.cargarUnidadesMedida();
  }

  ngOnDestroy(): void {
    if (this.searchDebounceTimer) {
      clearTimeout(this.searchDebounceTimer);
    }
  }

  recargar(): void {
    this.store.cargar();
  }

  cargarUnidadesMedida(): void {
    this.unidadesMedidaService.getUnidadesMedida().subscribe({
      next: (data) => this.unidades.set(data ?? []),
      error: () => this.unidades.set([]),
    });
  }

  onSearchInput(value: string): void {
    this.searchTerm.set(value);
    if (this.searchDebounceTimer) {
      clearTimeout(this.searchDebounceTimer);
    }
    this.searchDebounceTimer = setTimeout(() => {
      this.store.setSearch(value);
    }, 300);
  }

  onTipoChange(t: TipoArticulo | ''): void {
    this.store.setTipo(t);
  }

  onClaseChange(c: ClasificacionAbc | ''): void {
    this.store.setClase(c);
  }

  onEstadoChange(e: 'TODOS' | 'ACTIVOS' | 'INACTIVOS'): void {
    this.store.setEstado(e);
  }

  limpiarFiltros(): void {
    this.searchTerm.set('');
    this.store.limpiarFiltros();
  }

  onSortChange(field: CampoOrdenacion): void {
    this.store.toggleSort(field);
  }

  onPageChange(event: { page: number; pageSize: number }): void {
    if (this.store.pageSize() !== event.pageSize) {
      this.store.setPageSize(event.pageSize);
    }
    this.store.setPage(event.page);
  }

  // Creación y edición
  abrirNuevoArticulo(): void {
    this.formArticuloSeleccionado.set(null);
    this.showFormModal.set(true);
  }

  abrirEditarArticulo(art: ArticuloResponse): void {
    this.formArticuloSeleccionado.set(art);
    this.showFormModal.set(true);
  }

  onArticuloGuardado(event: { articulo: ArticuloResponse; abrirPlanificacion?: boolean }): void {
    if (this.formArticuloSeleccionado()) {
      this.store.actualizarArticuloLocal(event.articulo);
    } else {
      this.store.agregarArticuloLocal(event.articulo);
      if (event.abrirPlanificacion) {
        // Opción de configurar planificación directamente
        this.detalleArticulo.set(event.articulo);
        this.detalleTabInicial.set('planificacion');
        this.showDetalleModal.set(true);
      }
    }
  }

  // Nueva unidad de medida
  abrirNuevaUnidad(): void {
    this.showUnidadModal.set(true);
  }

  onUnidadCreada(nueva: UnidadMedidaResponse): void {
    this.unidades.update((list) => [...list, nueva]);
  }

  // Detalle
  abrirDetalle(art: ArticuloResponse, tab: 'general' | 'planificacion' | 'donde-se-usa' = 'general'): void {
    this.detalleArticulo.set(art);
    this.detalleTabInicial.set(tab);
    this.showDetalleModal.set(true);
  }

  // Cambio de clase ABC manual
  abrirCambiarClase(art: ArticuloResponse): void {
    this.claseAbcArticulo.set(art);
    this.showClaseAbcModal.set(true);
  }

  onClaseAbcCambiada(actualizado: ArticuloResponse): void {
    this.store.actualizarArticuloLocal(actualizado);
    if (this.detalleArticulo()?.id === actualizado.id) {
      this.detalleArticulo.set(actualizado);
    }
  }

  onArticuloActualizado(actualizado: ArticuloResponse): void {
    this.store.actualizarArticuloLocal(actualizado);
    if (this.detalleArticulo()?.id === actualizado.id) {
      this.detalleArticulo.set(actualizado);
    }
  }

  // Recálculo masivo ABC
  abrirCalcularAbc(): void {
    this.showCalcularAbcModal.set(true);
  }

  onCalculadoAbc(): void {
    // Captura estado anterior de clases para resaltar filas cambiadas
    const prevMap = new Map<number, string | null>(
      this.store.articulos().map((a) => [a.id, a.clasificacionAbc])
    );

    this.articulosService.getArticulos().subscribe({
      next: (nuevos) => {
        const changedIds = nuevos
          .filter((a) => prevMap.has(a.id) && prevMap.get(a.id) !== a.clasificacionAbc)
          .map((a) => a.id);

        this.store.articulos.set(nuevos ?? []);
        if (changedIds.length > 0) {
          this.store.destacarArticulos(changedIds);
        }
      },
      error: () => this.store.cargar(),
    });
  }

  // Desactivación lógica
  desactivarArticulo(art: ArticuloResponse): void {
    this.confirmationService.confirm({
      header: 'Desactivar artículo',
      message: `¿Desactivar el artículo ${art.codigo} – ${art.descripcion}? Dejará de estar disponible para nuevas estructuras.`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Desactivar', severity: 'danger' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.articulosService.disableArticulo(art.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Artículo desactivado',
              detail: `${art.codigo} – ${art.descripcion}`,
            });
            this.store.cambiarEstadoLocal(art.id, false);
            if (this.detalleArticulo()?.id === art.id) {
              this.detalleArticulo.update((curr) => (curr ? { ...curr, activo: false } : null));
            }
          },
          error: (err) => {
            const msg =
              err.error?.message ??
              err.error?.detail ??
              'No se pudo desactivar el artículo.';
            this.messageService.add({
              severity: 'error',
              summary: 'Error',
              detail: msg,
            });
          },
        });
      },
    });
  }

  // Reactivación
  reactivarArticulo(art: ArticuloResponse): void {
    this.confirmationService.confirm({
      header: 'Reactivar artículo',
      message: `¿Reactivar el artículo ${art.codigo} – ${art.descripcion}?`,
      icon: 'pi pi-check-circle',
      acceptButtonProps: { label: 'Reactivar', severity: 'primary' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.articulosService.activateArticulo(art.id).subscribe({
          next: (actualizado) => {
            this.messageService.add({
              severity: 'success',
              summary: 'Artículo reactivado',
              detail: `${art.codigo} – ${art.descripcion}`,
            });
            this.store.cambiarEstadoLocal(art.id, true);
            if (this.detalleArticulo()?.id === art.id) {
              this.detalleArticulo.update((curr) => (curr ? { ...curr, activo: true } : null));
            }
          },
          error: (err) => {
            const msg =
              err.error?.message ??
              err.error?.detail ??
              'No se pudo reactivar el artículo.';
            this.messageService.add({
              severity: 'error',
              summary: 'Error',
              detail: msg,
            });
          },
        });
      },
    });
  }
}
