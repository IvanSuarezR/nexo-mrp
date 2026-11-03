import { rolLabel } from '@core/permissions/role.model';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  input,
  output,
  signal,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PermisoResponse, RolResponse, UpsertRolRequest } from '../models/rol.model';
import { ModalBase } from '@shared/components/modal-base/modal-base';

export interface ModulePermissionGroup {
  moduleKey: string;
  moduleLabel: string;
  permissions: PermisoResponse[];
}

@Component({
  selector: 'app-permisos-modal',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalBase],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal-base
      [isOpen]="isOpen()"
      [title]="'Permisos de ' + etiquetaRol(role()?.nombre || 'Rol')"
      maxWidthClass="max-w-xl"
      [hasUnsavedChanges]="hasChanges()"
      (close)="onCancel()"
    >
      <!-- HEADER -->
      <div modal-header class="space-y-1.5">
        <div class="flex items-center gap-2 flex-wrap">
          <h2 class="text-base font-bold text-slate-900 tracking-tight">Permisos</h2>
          <span class="text-slate-300 font-normal">·</span>
          @if (role(); as r) {
            <span
              class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-bold border {{
                getRoleBadgeClass(r.nombre)
              }}"
            >
              {{ etiquetaRol(r.nombre) }}
            </span>
          }
        </div>
        <p class="text-xs text-slate-500 line-clamp-2">
          {{ getRoleDescription(role()?.nombre) }}
        </p>
      </div>

      <!-- BODY -->
      <div modal-body class="space-y-4">
        @if (errorMessage()) {
          <div
            class="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs flex items-center gap-2"
          >
            <svg class="w-4 h-4 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
              />
            </svg>
            <span>{{ errorMessage() }}</span>
          </div>
        }

        @if (isAdmin()) {
          <div
            class="p-3.5 bg-purple-50/80 border border-purple-200/80 text-purple-900 rounded-xl text-xs flex items-start gap-2.5"
          >
            <svg
              class="w-4 h-4 text-purple-600 shrink-0 mt-0.5"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
              />
            </svg>
            <div>
              <p class="font-semibold">Rol Administrador protegido</p>
              <p class="text-[11px] text-purple-800 mt-0.5">
                El rol ADMINISTRADOR conserva siempre todos los permisos para asegurar la
                administración continua del sistema.
              </p>
            </div>
          </div>
        } @else if (isSystem()) {
          <div
            class="p-3.5 bg-blue-50/80 border border-blue-200/80 text-blue-900 rounded-xl text-xs flex items-start gap-2.5"
          >
            <svg
              class="w-4 h-4 text-blue-600 shrink-0 mt-0.5"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                stroke-width="2"
                d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
              />
            </svg>
            <div>
              <p class="font-semibold">Rol base del sistema (solo lectura)</p>
              <p class="text-[11px] text-blue-800 mt-0.5">
                Los roles estándar del sistema están protegidos globalmente. Para definir permisos específicos,
                crea un rol personalizado para tu empresa con el botón "Nuevo Rol".
              </p>
            </div>
          </div>
        }

        <!-- Grupos de Permisos -->
        <div class="space-y-3">
          @for (group of groupedPermissions(); track group.moduleKey) {
            <div class="bg-white rounded-xl border border-slate-200/80 p-4 shadow-2xs space-y-3">
              <!-- Encabezado del Grupo con Seleccionar Todo -->
              <div class="flex items-center justify-between pb-2 border-b border-slate-100">
                <div class="flex items-center gap-2">
                  <span class="text-xs font-bold text-slate-800 tracking-tight">{{
                    group.moduleLabel
                  }}</span>
                  <span class="text-[10px] text-muted font-medium">
                    ({{ getGroupSelectedCount(group) }}/{{ group.permissions.length }})
                  </span>
                </div>

                @if (!isReadOnly()) {
                  <label
                    class="inline-flex items-center gap-1.5 text-[11px] text-blue-600 font-medium hover:text-blue-700 cursor-pointer select-none"
                  >
                    <input
                      type="checkbox"
                      [checked]="isGroupAllSelected(group)"
                      [indeterminate]="isGroupIndeterminate(group)"
                      (change)="toggleGroup(group, $any($event.target).checked)"
                      class="w-3.5 h-3.5 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                    />
                    <span>Todo</span>
                  </label>
                }
              </div>

              <!-- Lista de Checkboxes de Acciones en Línea -->
              <div class="flex flex-wrap items-center gap-x-4 gap-y-2.5">
                @for (perm of group.permissions; track perm.id) {
                  <label
                    class="inline-flex items-center gap-2 text-xs text-slate-700 select-none {{
                      isReadOnly()
                        ? 'opacity-70 cursor-not-allowed'
                        : 'cursor-pointer hover:text-slate-900'
                    }}"
                  >
                    <input
                      type="checkbox"
                      [checked]="isAdmin() || isSelected(perm.id)"
                      [disabled]="isReadOnly()"
                      (change)="togglePermission(perm.id, $any($event.target).checked)"
                      class="w-4 h-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500 disabled:bg-slate-100"
                    />
                    <span class="font-medium">{{ getAccionLabel(perm.accion) }}</span>
                  </label>
                }
              </div>
            </div>
          }
        </div>
      </div>

      <!-- FOOTER -->
      <div modal-footer class="flex items-center justify-between gap-3">
        <div class="text-xs font-medium">
          @if (!isReadOnly()) {
            @if (hasChanges()) {
              <span class="inline-flex items-center gap-1.5 text-amber-600">
                <span class="w-2 h-2 rounded-full bg-amber-500 animate-pulse"></span>
                {{ diffCount() }} cambio(s) sin guardar
              </span>
            } @else {
              <span class="text-muted">Sin cambios pendientes</span>
            }
          }
        </div>

        <div class="flex items-center gap-2">
          @if (!isReadOnly()) {
            <button
              type="button"
              (click)="revertChanges()"
              [disabled]="!hasChanges() || saving()"
              class="px-3.5 py-2 border border-slate-200 bg-white rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-50 disabled:opacity-40 transition-colors cursor-pointer"
            >
              Descartar
            </button>

            <button
              type="button"
              (click)="handleSave()"
              [disabled]="!hasChanges() || saving() || selectedIds().length === 0"
              class="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-xs font-semibold disabled:opacity-40 transition-colors inline-flex items-center gap-2 cursor-pointer shadow-xs shadow-blue-500/20"
            >
              @if (saving()) {
                <div
                  class="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"
                ></div>
                <span>Guardando…</span>
              } @else {
                <span>Guardar cambios</span>
              }
            </button>
          } @else {
            <button
              type="button"
              (click)="onCancel()"
              class="px-4 py-2 border border-slate-200 bg-white rounded-xl text-xs font-semibold text-slate-700 hover:bg-slate-50 transition-colors"
            >
              Cerrar
            </button>
          }
        </div>
      </div>
    </app-modal-base>
  `,
})
export class PermisosModal {
  readonly role = input<RolResponse | null>(null);
  readonly isSystem = input<boolean>(false);
  readonly catalog = input<PermisoResponse[]>([]);
  readonly isOpen = input<boolean>(false);
  readonly saving = input<boolean>(false);
  readonly errorMessage = input<string | null>(null);

  readonly close = output<void>();
  readonly save = output<UpsertRolRequest>();

  readonly selectedIds = signal<number[]>([]);
  private initialIds: number[] = [];

  constructor() {
    effect(
      () => {
        const r = this.role();
        if (this.isOpen() && r) {
          const ids = r.permisos.map((p) => p.id);
          this.initialIds = [...ids];
          this.selectedIds.set([...ids]);
        }
      },
      { allowSignalWrites: true },
    );
  }

  protected readonly etiquetaRol = rolLabel;
  readonly isAdmin = computed(() => this.role()?.nombre === 'ADMINISTRADOR');
  readonly isReadOnly = computed(() => this.isAdmin() || this.isSystem());

  readonly groupedPermissions = computed<ModulePermissionGroup[]>(() => {
    const list = this.catalog();
    const map = new Map<string, PermisoResponse[]>();
    for (const p of list) {
      const arr = map.get(p.modulo) ?? [];
      arr.push(p);
      map.set(p.modulo, arr);
    }
    return [...map.entries()].map(([moduleKey, permissions]) => ({
      moduleKey,
      moduleLabel: this.getModuloLabel(moduleKey),
      permissions,
    }));
  });

  readonly hasChanges = computed(() => {
    if (this.isReadOnly()) return false;
    const current = [...this.selectedIds()].sort((a, b) => a - b).join(',');
    const initial = [...this.initialIds].sort((a, b) => a - b).join(',');
    return current !== initial;
  });

  readonly diffCount = computed(() => {
    const current = new Set(this.selectedIds());
    const initial = new Set(this.initialIds);
    let diff = 0;
    for (const id of current) {
      if (!initial.has(id)) diff++;
    }
    for (const id of initial) {
      if (!current.has(id)) diff++;
    }
    return diff;
  });

  isSelected(id: number): boolean {
    return this.selectedIds().includes(id);
  }

  togglePermission(id: number, checked: boolean): void {
    if (this.isReadOnly()) return;
    const set = new Set(this.selectedIds());
    checked ? set.add(id) : set.delete(id);
    this.selectedIds.set([...set]);
  }

  getGroupSelectedCount(group: ModulePermissionGroup): number {
    if (this.isAdmin()) return group.permissions.length;
    return group.permissions.filter((p) => this.selectedIds().includes(p.id)).length;
  }

  isGroupAllSelected(group: ModulePermissionGroup): boolean {
    if (this.isAdmin()) return true;
    return (
      group.permissions.length > 0 &&
      group.permissions.every((p) => this.selectedIds().includes(p.id))
    );
  }

  isGroupIndeterminate(group: ModulePermissionGroup): boolean {
    if (this.isAdmin()) return false;
    const count = this.getGroupSelectedCount(group);
    return count > 0 && count < group.permissions.length;
  }

  toggleGroup(group: ModulePermissionGroup, checked: boolean): void {
    if (this.isReadOnly()) return;
    const set = new Set(this.selectedIds());
    for (const p of group.permissions) {
      checked ? set.add(p.id) : set.delete(p.id);
    }
    this.selectedIds.set([...set]);
  }

  revertChanges(): void {
    this.selectedIds.set([...this.initialIds]);
  }

  handleSave(): void {
    const r = this.role();
    if (!r || this.isAdmin()) return;
    this.save.emit({
      nombre: r.nombre,
      permisoIds: this.selectedIds(),
    });
  }

  onCancel(): void {
    this.close.emit();
  }

  getModuloLabel(modulo: string): string {
    const map: Record<string, string> = {
      SEGURIDAD: 'Administración y Seguridad',
      PARAMETROS_SISTEMA: 'Parámetros del sistema',
      ARTICULOS: 'Productos y Artículos',
      BOM: 'Estructuras (BOM)',
      ALMACENES: 'Almacenes y Ubicaciones',
      INVENTARIO: 'Inventarios y Movimientos',
      PERSONALIZACION: 'Personalización de la empresa',
    };
    return map[modulo] ?? modulo.replaceAll('_', ' ');
  }

  getAccionLabel(accion: string): string {
    const map: Record<string, string> = {
      CONSULTAR: 'Consultar',
      CREAR: 'Crear',
      EDITAR: 'Editar',
      DESACTIVAR: 'Desactivar',
    };
    return map[accion] ?? accion;
  }

  getRoleDescription(name?: string): string {
    if (!name) return '';
    const descriptions: Record<string, string> = {
      ADMINISTRADOR:
        'Acceso total a la configuración, auditoría, usuarios y todos los módulos operativos.',
      PLANIFICADOR:
        'Gestión de artículos, listas de materiales (BOM), parámetros de planificación y MPS.',
      COMPRADOR: 'Gestión de proveedores, solicitudes de compra y órdenes de compra de materiales.',
      ALMACENERO: 'Control de almacenes, ubicaciones físicas, saldos, movimientos y kardex.',
      JEFE_PRODUCCION:
        'Supervisión de pedidos, órdenes de producción, consumos y capacidad de promesa (ATP).',
    };
    return descriptions[name] ?? 'Rol personalizado con permisos asignados por el administrador.';
  }

  getRoleBadgeClass(name: string): string {
    const map: Record<string, string> = {
      ADMINISTRADOR: 'bg-purple-50 text-purple-700 border-purple-200',
      PLANIFICADOR: 'bg-blue-50 text-blue-700 border-blue-200',
      COMPRADOR: 'bg-amber-50 text-amber-700 border-amber-200',
      ALMACENERO: 'bg-emerald-50 text-emerald-700 border-emerald-200',
      JEFE_PRODUCCION: 'bg-rose-50 text-rose-700 border-rose-200',
    };
    return map[name] ?? 'bg-indigo-50 text-indigo-700 border-indigo-200';
  }
}
