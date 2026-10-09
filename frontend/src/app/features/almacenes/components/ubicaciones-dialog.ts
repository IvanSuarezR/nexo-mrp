import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { Almacen } from '../../../shared/models/almacen.model';
import { UbicacionResponse } from '../../ubicaciones/models/ubicacion.model';
import { UbicacionesService } from '../../ubicaciones/services/ubicaciones.service';

@Component({
  selector: 'app-ubicaciones-dialog',
  standalone: true,
  imports: [CommonModule, FormsModule, DialogModule, SkeletonModule, TooltipModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p-dialog
      [visible]="visible()"
      (visibleChange)="onVisibleChange($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      [draggable]="false"
      [resizable]="false"
      styleClass="w-full max-w-2xl mx-4 !rounded-2xl overflow-hidden shadow-2xl"
    >
      <!-- HEADER PERSONALIZADO -->
      <ng-template #header>
        <div class="flex items-center justify-between gap-3 w-full pr-6">
          <div class="flex items-center gap-2.5">
            <div class="w-8 h-8 rounded-lg bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <i class="pi pi-map-marker text-sm"></i>
            </div>
            <div>
              <div class="flex items-center gap-2">
                <h2 class="text-sm sm:text-base font-bold text-[#0F172A] tracking-tight">
                  Ubicaciones de {{ almacen()?.nombre }}
                </h2>
                @if (almacen(); as a) {
                  @if (a.activo) {
                    <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200">
                      <span class="w-1 h-1 rounded-full bg-emerald-500"></span>
                      <span>Activo</span>
                    </span>
                  } @else {
                    <span class="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-semibold bg-slate-100 text-slate-600 border border-slate-200">
                      <span class="w-1 h-1 rounded-full bg-slate-400"></span>
                      <span>Inactivo</span>
                    </span>
                  }
                }
              </div>
              <p class="text-[11px] text-[#64748B]">
                Organización física de estanterías, pasillos y posiciones.
              </p>
            </div>
          </div>
        </div>
      </ng-template>

      <!-- CONTENIDO -->
      <div class="space-y-3.5 pt-1">
        
        <!-- AVISO SI EL ALMACÉN ESTÁ INACTIVO (Solo lectura) -->
        @if (almacen() && !almacen()?.activo) {
          <div class="p-3 bg-slate-50 border border-slate-200 rounded-xl text-slate-600 text-xs flex items-center gap-2">
            <i class="pi pi-lock text-slate-500 text-sm"></i>
            <span>
              <strong>Almacén inactivo:</strong> este almacén se encuentra desactivado. La consulta de ubicaciones está en modo solo lectura.
            </span>
          </div>
        }

        <!-- FILA DE ALTA RÁPIDA (Solo si está activo y tiene ALMACENES_CREAR) -->
        @if (almacen()?.activo && canCrear()) {
          <div class="p-2.5 bg-slate-50 border border-[#E2E8F0] rounded-xl flex items-center gap-2">
            <div class="relative flex-1">
              <i class="pi pi-plus absolute left-3 top-1/2 -translate-y-1/2 text-slate-400 text-xs"></i>
              <input
                type="text"
                [(ngModel)]="nuevoNombre"
                (keydown.enter)="agregarUbicacion()"
                maxlength="50"
                placeholder="Nombre de la nueva ubicación (ej. Pasillo A - Estante 3)..."
                class="w-full h-8 pl-8 pr-3 bg-white border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-[#2563EB] transition-all"
              />
            </div>
            <button
              type="button"
              (click)="agregarUbicacion()"
              [disabled]="!nuevoNombre().trim() || agregando()"
              class="h-8 px-3.5 bg-[#2563EB] hover:bg-[#1D4ED8] disabled:opacity-50 disabled:cursor-not-allowed text-white rounded-lg text-xs font-semibold shadow-xs transition-all cursor-pointer inline-flex items-center gap-1.5 shrink-0"
            >
              @if (agregando()) {
                <i class="pi pi-spinner animate-spin text-xs"></i>
              } @else {
                <i class="pi pi-check text-xs"></i>
              }
              <span>Agregar</span>
            </button>
          </div>
        }

        <!-- BUSCADOR INTERNO DE UBICACIONES -->
        <div class="flex items-center justify-between gap-3">
          <div class="relative w-full sm:w-64">
            <i class="pi pi-search absolute left-2.5 top-1/2 -translate-y-1/2 text-slate-400 text-xs"></i>
            <input
              type="text"
              [(ngModel)]="filtroTexto"
              placeholder="Buscar ubicación..."
              class="w-full h-7 pl-7 pr-3 bg-slate-50 border border-[#E2E8F0] rounded-lg text-xs text-[#0F172A] placeholder-slate-400 focus:outline-none focus:ring-1 focus:ring-blue-500 focus:bg-white transition-all"
            />
          </div>
          <span class="text-[11px] text-[#64748B] font-mono shrink-0">
            {{ ubicacionesFiltradas().length }} de {{ ubicaciones().length }}
          </span>
        </div>

        <!-- ERROR O ALERTA -->
        @if (error()) {
          <div class="p-2.5 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs flex items-center justify-between gap-2">
            <div class="flex items-center gap-2">
              <i class="pi pi-exclamation-circle text-red-600"></i>
              <span>{{ error() }}</span>
            </div>
            <button
              type="button"
              (click)="cargarUbicaciones()"
              class="font-semibold underline hover:text-red-900 cursor-pointer">
              Reintentar
            </button>
          </div>
        }

        <!-- TABLA DE UBICACIONES -->
        <div class="border border-[#E2E8F0] rounded-xl overflow-hidden bg-white shadow-2xs">
          <div class="overflow-x-auto max-h-[320px]">
            <table class="w-full text-left border-collapse text-[0.8125rem]">
              <thead class="sticky top-0 z-10 bg-[#F8FAFC] border-b border-[#E2E8F0] text-[0.6875rem] font-semibold text-[#64748B] uppercase tracking-wider">
                <tr>
                  <th class="py-2.5 px-3 w-16 text-center">ID</th>
                  <th class="py-2.5 px-3">Ubicación</th>
                  @if (almacen()?.activo) {
                    <th class="py-2.5 px-3 w-28 text-center">Acciones</th>
                  }
                </tr>
              </thead>
              <tbody class="divide-y divide-slate-100">
                @if (cargando()) {
                  @for (i of [1, 2, 3]; track i) {
                    <tr class="h-10">
                      <td class="py-2 px-3 text-center"><p-skeleton width="1.5rem" height="0.875rem" styleClass="mx-auto" /></td>
                      <td class="py-2 px-3"><p-skeleton width="12rem" height="0.875rem" /></td>
                      @if (almacen()?.activo) {
                        <td class="py-2 px-3 text-center"><p-skeleton width="4rem" height="1.25rem" styleClass="mx-auto" /></td>
                      }
                    </tr>
                  }
                } @else if (ubicacionesFiltradas().length === 0) {
                  <tr>
                    <td [attr.colspan]="almacen()?.activo ? 3 : 2" class="py-8 px-4 text-center">
                      <div class="flex flex-col items-center gap-1.5 text-slate-400">
                        <i class="pi pi-inbox text-2xl"></i>
                        <p class="text-xs font-semibold text-slate-700">
                          {{ filtroTexto() ? 'Sin resultados para la búsqueda' : 'Este almacén aún no tiene ubicaciones' }}
                        </p>
                        @if (!filtroTexto() && almacen()?.activo && canCrear()) {
                          <p class="text-[11px] text-slate-500">
                            Usa el campo superior para registrar la primera posición.
                          </p>
                        }
                      </div>
                    </td>
                  </tr>
                } @else {
                  @for (u of ubicacionesFiltradas(); track u.id) {
                    <tr class="hover:bg-slate-50/70 transition-colors">
                      <!-- ID -->
                      <td class="py-2 px-3 text-center font-mono text-[11px] text-[#64748B]">
                        #{{ u.id }}
                      </td>

                      <!-- NOMBRE O EDICIÓN EN LÍNEA -->
                      <td class="py-2 px-3">
                        @if (editingId() === u.id) {
                          <div class="flex items-center gap-1.5">
                            <input
                              type="text"
                              [(ngModel)]="editingNombre"
                              (keydown.enter)="guardarEdicion(u)"
                              (keydown.escape)="cancelarEdicion()"
                              maxlength="50"
                              class="w-full h-7 px-2 bg-white border border-[#2563EB] rounded text-xs text-[#0F172A] focus:outline-none"
                              #editInput
                            />
                            <button
                              type="button"
                              (click)="guardarEdicion(u)"
                              [disabled]="guardandoEdicion()"
                              class="w-7 h-7 rounded text-emerald-600 hover:bg-emerald-50 inline-flex items-center justify-center cursor-pointer"
                              title="Guardar">
                              <i class="pi pi-check text-xs"></i>
                            </button>
                            <button
                              type="button"
                              (click)="cancelarEdicion()"
                              class="w-7 h-7 rounded text-slate-400 hover:bg-slate-100 inline-flex items-center justify-center cursor-pointer"
                              title="Cancelar">
                              <i class="pi pi-times text-xs"></i>
                            </button>
                          </div>
                        } @else {
                          <span class="text-xs font-medium text-[#0F172A]">
                            {{ u.nombre }}
                          </span>
                        }
                      </td>

                      <!-- ACCIONES -->
                      @if (almacen()?.activo) {
                        <td class="py-2 px-3 text-center">
                          <div class="flex items-center justify-center gap-1">
                            
                            <!-- Editar (con ALMACENES_EDITAR) -->
                            @if (canEditar() && editingId() !== u.id) {
                              <button
                                type="button"
                                (click)="iniciarEdicion(u)"
                                pTooltip="Editar nombre"
                                tooltipPosition="top"
                                aria-label="Editar ubicación"
                                class="w-6 h-6 inline-flex items-center justify-center rounded text-[#64748B] hover:text-amber-600 hover:bg-amber-50 transition cursor-pointer">
                                <i class="pi pi-pencil text-[11px]"></i>
                              </button>
                            }

                            <!-- Eliminar (con ALMACENES_DESACTIVAR) -->
                            @if (canDesactivar() && editingId() !== u.id) {
                              <button
                                type="button"
                                (click)="confirmarEliminacion(u)"
                                pTooltip="Eliminar ubicación"
                                tooltipPosition="top"
                                aria-label="Eliminar ubicación"
                                class="w-6 h-6 inline-flex items-center justify-center rounded text-[#64748B] hover:text-red-600 hover:bg-red-50 transition cursor-pointer">
                                <i class="pi pi-trash text-[11px]"></i>
                              </button>
                            }

                          </div>
                        </td>
                      }
                    </tr>
                  }
                }
              </tbody>
            </table>
          </div>
        </div>

        <!-- PIE DEL DIALOG -->
        <div class="flex items-center justify-end pt-2 border-t border-slate-100">
          <button
            type="button"
            (click)="cerrar()"
            class="px-4 py-2 text-xs font-semibold text-[#64748B] hover:text-[#0F172A] hover:bg-slate-100 rounded-lg transition-colors cursor-pointer"
          >
            Cerrar
          </button>
        </div>
      </div>
    </p-dialog>

    <!-- Modal de confirmación para eliminar ubicación -->
    <p-dialog
      [visible]="showConfirmDelete()"
      (visibleChange)="showConfirmDelete.set($event)"
      [modal]="true"
      [dismissableMask]="true"
      [closeOnEscape]="true"
      styleClass="w-full max-w-sm mx-4 !rounded-2xl overflow-hidden shadow-2xl"
      header="Eliminar ubicación"
    >
      <div class="space-y-4 pt-1">
        <div class="flex items-start gap-3 p-3 bg-red-50 border border-red-200/80 rounded-xl text-red-900">
          <i class="pi pi-trash text-red-600 text-base mt-0.5 shrink-0"></i>
          <p class="text-xs leading-relaxed">
            ¿Eliminar la ubicación <strong>{{ ubicacionAEliminar()?.nombre }}</strong>?
            Los movimientos históricos conservarán su registro.
          </p>
        </div>

        <div class="flex items-center justify-end gap-2 pt-2 border-t border-slate-100">
          <button
            type="button"
            (click)="showConfirmDelete.set(false)"
            [disabled]="eliminando()"
            class="px-3.5 py-1.5 text-xs font-semibold text-[#64748B] hover:bg-slate-100 rounded-lg transition cursor-pointer"
          >
            Cancelar
          </button>
          <button
            type="button"
            (click)="ejecutarEliminacion()"
            [disabled]="eliminando()"
            class="px-4 py-1.5 text-xs font-semibold text-white bg-red-600 hover:bg-red-700 rounded-lg shadow-xs transition cursor-pointer inline-flex items-center gap-1.5"
          >
            @if (eliminando()) {
              <i class="pi pi-spinner animate-spin text-xs"></i>
              <span>Eliminando...</span>
            } @else {
              <span>Eliminar</span>
            }
          </button>
        </div>
      </div>
    </p-dialog>
  `,
})
export class UbicacionesDialog {
  private readonly ubicacionesService = inject(UbicacionesService);

  readonly visible = input<boolean>(false);
  readonly almacen = input<Almacen | null>(null);
  readonly canCrear = input<boolean>(false);
  readonly canEditar = input<boolean>(false);
  readonly canDesactivar = input<boolean>(false);

  readonly visibleChange = output<boolean>();
  readonly ubicacionCambiada = output<void>();
  readonly toastMessage = output<{ severity: string; summary: string; detail: string }>();

  readonly ubicaciones = signal<UbicacionResponse[]>([]);
  readonly cargando = signal<boolean>(false);
  readonly error = signal<string | null>(null);

  readonly filtroTexto = signal<string>('');
  readonly nuevoNombre = signal<string>('');
  readonly agregando = signal<boolean>(false);

  // Edición en línea
  readonly editingId = signal<number | null>(null);
  readonly editingNombre = signal<string>('');
  readonly guardandoEdicion = signal<boolean>(false);

  // Eliminación con confirmación
  readonly showConfirmDelete = signal<boolean>(false);
  readonly ubicacionAEliminar = signal<UbicacionResponse | null>(null);
  readonly eliminando = signal<boolean>(false);

  readonly ubicacionesFiltradas = computed(() => {
    const term = this.filtroTexto().trim().toLowerCase();
    if (!term) return this.ubicaciones();
    return this.ubicaciones().filter(
      (u) => u.nombre.toLowerCase().includes(term) || String(u.id).includes(term)
    );
  });

  constructor() {
    effect(() => {
      const isVis = this.visible();
      const alm = this.almacen();

      if (isVis && alm) {
        this.error.set(null);
        this.filtroTexto.set('');
        this.nuevoNombre.set('');
        this.editingId.set(null);
        this.showConfirmDelete.set(false);
        this.cargarUbicaciones();
      }
    });
  }

  cargarUbicaciones(): void {
    const alm = this.almacen();
    if (!alm) return;

    this.cargando.set(true);
    this.error.set(null);

    this.ubicacionesService.getUbicaciones(alm.id).subscribe({
      next: (list) => {
        this.ubicaciones.set(list);
        this.cargando.set(false);
      },
      error: (err) => {
        console.error('Error al cargar ubicaciones:', err);
        this.error.set('No se pudieron cargar las ubicaciones.');
        this.cargando.set(false);
      },
    });
  }

  agregarUbicacion(): void {
    const alm = this.almacen();
    const nombre = this.nuevoNombre().trim();
    if (!alm || !nombre || this.agregando()) return;

    this.agregando.set(true);
    this.error.set(null);

    this.ubicacionesService.createUbicacion(alm.id, { nombre }).subscribe({
      next: (creada) => {
        this.ubicaciones.update((list) => [...list, creada]);
        this.nuevoNombre.set('');
        this.agregando.set(false);
        this.toastMessage.emit({
          severity: 'success',
          summary: 'Éxito',
          detail: 'Ubicación agregada correctamente',
        });
        this.ubicacionCambiada.emit();
      },
      error: (err) => {
        this.agregando.set(false);
        console.error('Error al agregar ubicación:', err);
        const msg = err.error?.message || err.error?.error || 'No se pudo agregar la ubicación.';
        this.error.set(msg);
      },
    });
  }

  iniciarEdicion(u: UbicacionResponse): void {
    this.editingId.set(u.id);
    this.editingNombre.set(u.nombre);
  }

  cancelarEdicion(): void {
    this.editingId.set(null);
    this.editingNombre.set('');
  }

  guardarEdicion(u: UbicacionResponse): void {
    const alm = this.almacen();
    const nombre = this.editingNombre().trim();
    if (!alm || !nombre || this.guardandoEdicion()) return;

    if (nombre === u.nombre) {
      this.cancelarEdicion();
      return;
    }

    this.guardandoEdicion.set(true);

    this.ubicacionesService.updateUbicacion(alm.id, u.id, { nombre }).subscribe({
      next: (actualizada) => {
        this.ubicaciones.update((list) =>
          list.map((item) => (item.id === u.id ? actualizada : item))
        );
        this.guardandoEdicion.set(false);
        this.cancelarEdicion();
        this.toastMessage.emit({
          severity: 'success',
          summary: 'Éxito',
          detail: 'Ubicación actualizada correctamente',
        });
        this.ubicacionCambiada.emit();
      },
      error: (err) => {
        this.guardandoEdicion.set(false);
        console.error('Error al actualizar ubicación:', err);
        const msg = err.error?.message || err.error?.error || 'No se pudo actualizar la ubicación.';
        this.toastMessage.emit({
          severity: 'error',
          summary: 'Error',
          detail: msg,
        });
      },
    });
  }

  confirmarEliminacion(u: UbicacionResponse): void {
    this.ubicacionAEliminar.set(u);
    this.showConfirmDelete.set(true);
  }

  ejecutarEliminacion(): void {
    const alm = this.almacen();
    const u = this.ubicacionAEliminar();
    if (!alm || !u || this.eliminando()) return;

    this.eliminando.set(true);

    this.ubicacionesService.deleteUbicacion(alm.id, u.id).subscribe({
      next: () => {
        this.ubicaciones.update((list) => list.filter((item) => item.id !== u.id));
        this.eliminando.set(false);
        this.showConfirmDelete.set(false);
        this.ubicacionAEliminar.set(null);
        this.toastMessage.emit({
          severity: 'success',
          summary: 'Éxito',
          detail: 'Ubicación eliminada',
        });
        this.ubicacionCambiada.emit();
      },
      error: (err) => {
        this.eliminando.set(false);
        console.error('Error al eliminar ubicación:', err);
        const msg = err.error?.message || err.error?.error || 'No se pudo eliminar la ubicación.';
        this.toastMessage.emit({
          severity: 'error',
          summary: 'Error',
          detail: msg,
        });
        this.showConfirmDelete.set(false);
      },
    });
  }

  cerrar(): void {
    this.visibleChange.emit(false);
    this.cancelarEdicion();
  }

  onVisibleChange(val: boolean): void {
    if (!val) {
      this.cerrar();
    } else {
      this.visibleChange.emit(true);
    }
  }
}
