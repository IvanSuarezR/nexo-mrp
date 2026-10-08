import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  effect,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PermisoResponse, UpsertRolRequest } from '../models/rol.model';
import { ModalBase } from '../../../shared/components/modal-base/modal-base';

interface ModulePermissionGroup {
  moduleKey: string;
  moduleLabel: string;
  permissions: PermisoResponse[];
}

@Component({
  selector: 'app-nuevo-rol-modal',
  standalone: true,
  imports: [CommonModule, FormsModule, ModalBase],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal-base
      [isOpen]="isOpen()"
      title="Nuevo rol"
      maxWidthClass="max-w-xl"
      [hasUnsavedChanges]="hasInput()"
      (close)="handleCancel()"
    >
      <!-- HEADER -->
      <div modal-header class="space-y-1">
        <h2 class="text-base font-bold text-slate-900 tracking-tight">Nuevo rol</h2>
        <p class="text-xs text-slate-500">
          Define el nombre y los permisos iniciales del nuevo perfil de acceso.
        </p>
      </div>

      <!-- BODY -->
      <div modal-body class="space-y-4">
        @if (errorMessage()) {
          <div class="p-3 bg-red-50 border border-red-200 text-red-700 rounded-xl text-xs flex items-center gap-2">
            <svg class="w-4 h-4 shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            <span>{{ errorMessage() }}</span>
          </div>
        }

        <!-- Campo Nombre -->
        <div>
          <label for="rol-nombre-input" class="block text-xs font-bold text-slate-700 mb-1">
            Nombre del rol <span class="text-red-500">*</span>
          </label>
          <input
            #nameInput
            id="rol-nombre-input"
            type="text"
            maxlength="50"
            [ngModel]="nombre()"
            (ngModelChange)="onNombreChange($event)"
            placeholder="Ej. SUPERVISOR_PLANTA"
            class="w-full border rounded-xl px-3.5 py-2.5 text-xs focus:outline-none transition-colors {{
              nombreError()
                ? 'border-red-300 bg-red-50/30 focus:border-red-500'
                : 'border-slate-200 focus:border-blue-500 bg-white'
            }}"
          />
          @if (nombreError()) {
            <p class="text-[11px] text-red-600 mt-1 font-medium">{{ nombreError() }}</p>
          } @else {
            <p class="text-[10px] text-slate-400 mt-1">
              El backend normalizará a mayúsculas con guiones bajos (máx. 50 caracteres).
            </p>
          }
        </div>

        <!-- Campo Descripción (informativo) -->
        <div>
          <label for="rol-desc-input" class="block text-xs font-bold text-slate-700 mb-1">
            Descripción <span class="text-slate-400 font-normal">(opcional)</span>
          </label>
          <input
            id="rol-desc-input"
            type="text"
            maxlength="150"
            [ngModel]="descripcion()"
            (ngModelChange)="descripcion.set($event)"
            placeholder="Ej. Responsable de supervisar órdenes y operarios de línea"
            class="w-full border border-slate-200 rounded-xl px-3.5 py-2 text-xs focus:outline-none focus:border-blue-500 bg-white"
          />
        </div>

        <!-- Selección de Permisos Iniciales -->
        <div class="space-y-2 pt-2 border-t border-slate-200/80">
          <div class="flex items-center justify-between">
            <span class="text-xs font-bold text-slate-800">
              Permisos iniciales <span class="text-red-500">*</span>
            </span>
            <span class="text-[11px] text-slate-500 font-medium">
              {{ selectedPermissionIds().length }} seleccionados
            </span>
          </div>

          @if (permisosError()) {
            <p class="text-[11px] text-red-600 font-medium">{{ permisosError() }}</p>
          }

          <div class="space-y-3 max-h-60 overflow-y-auto pr-1 custom-scrollbar">
            @for (group of groupedPermissions(); track group.moduleKey) {
              <div class="bg-white rounded-xl border border-slate-200/80 p-3 shadow-2xs space-y-2">
                <div class="flex items-center justify-between pb-1.5 border-b border-slate-100">
                  <span class="text-xs font-bold text-slate-700">{{ group.moduleLabel }}</span>
                  <label class="inline-flex items-center gap-1.5 text-[11px] text-blue-600 font-medium hover:text-blue-700 cursor-pointer select-none">
                    <input
                      type="checkbox"
                      [checked]="isGroupAllSelected(group)"
                      [indeterminate]="isGroupIndeterminate(group)"
                      (change)="toggleGroup(group, $any($event.target).checked)"
                      class="w-3.5 h-3.5 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                    />
                    <span>Todo</span>
                  </label>
                </div>

                <div class="flex flex-wrap items-center gap-x-4 gap-y-2">
                  @for (perm of group.permissions; track perm.id) {
                    <label class="inline-flex items-center gap-2 text-xs text-slate-700 cursor-pointer hover:text-slate-900 select-none">
                      <input
                        type="checkbox"
                        [checked]="isPermissionSelected(perm.id)"
                        (change)="togglePermission(perm.id, $any($event.target).checked)"
                        class="w-4 h-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                      />
                      <span>{{ getAccionLabel(perm.accion) }}</span>
                    </label>
                  }
                </div>
              </div>
            }
          </div>
        </div>
      </div>

      <!-- FOOTER -->
      <div modal-footer class="flex items-center justify-end gap-2">
        <button
          type="button"
          (click)="handleCancel()"
          class="px-4 py-2 border border-slate-200 bg-white rounded-xl text-xs font-semibold text-slate-600 hover:bg-slate-50 transition-colors cursor-pointer"
        >
          Cancelar
        </button>

        <button
          type="button"
          (click)="handleSubmit()"
          [disabled]="saving() || !isValid()"
          class="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-xs font-semibold disabled:opacity-40 transition-colors inline-flex items-center gap-2 cursor-pointer shadow-xs shadow-blue-500/20"
        >
          @if (saving()) {
            <div class="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
            <span>Creando rol…</span>
          } @else {
            <span>Crear rol</span>
          }
        </button>
      </div>
    </app-modal-base>
  `,
})
export class NuevoRolModal {
  readonly isOpen = input<boolean>(false);
  readonly catalog = input<PermisoResponse[]>([]);
  readonly saving = input<boolean>(false);
  readonly errorMessage = input<string | null>(null);

  readonly close = output<void>();
  readonly create = output<UpsertRolRequest>();

  private readonly nameInput = viewChild<ElementRef<HTMLInputElement>>('nameInput');

  readonly nombre = signal('');
  readonly descripcion = signal('');
  readonly selectedPermissionIds = signal<number[]>([]);
  readonly touched = signal(false);

  constructor() {
    effect(() => {
      if (this.isOpen()) {
        this.nombre.set('');
        this.descripcion.set('');
        this.selectedPermissionIds.set([]);
        this.touched.set(false);
        setTimeout(() => {
          this.nameInput()?.nativeElement.focus();
        }, 100);
      }
    });
  }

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

  readonly hasInput = computed(() => {
    return this.nombre().trim().length > 0 || this.selectedPermissionIds().length > 0;
  });

  readonly nombreError = computed(() => {
    if (!this.touched()) return null;
    const val = this.nombre().trim();
    if (!val) return 'El nombre del rol es obligatorio.';
    if (val.length < 3) return 'El nombre debe tener al menos 3 caracteres.';
    if (val.length > 50) return 'El nombre no puede exceder 50 caracteres.';
    return null;
  });

  readonly permisosError = computed(() => {
    if (!this.touched()) return null;
    if (this.selectedPermissionIds().length === 0) {
      return 'Debes seleccionar al menos un permiso para el rol.';
    }
    return null;
  });

  readonly isValid = computed(() => {
    const n = this.nombre().trim();
    return n.length >= 3 && n.length <= 50 && this.selectedPermissionIds().length > 0;
  });

  onNombreChange(val: string): void {
    this.nombre.set(val);
  }

  isPermissionSelected(id: number): boolean {
    return this.selectedPermissionIds().includes(id);
  }

  togglePermission(id: number, checked: boolean): void {
    const set = new Set(this.selectedPermissionIds());
    checked ? set.add(id) : set.delete(id);
    this.selectedPermissionIds.set([...set]);
  }

  isGroupAllSelected(group: ModulePermissionGroup): boolean {
    return group.permissions.length > 0 && group.permissions.every((p) => this.selectedPermissionIds().includes(p.id));
  }

  isGroupIndeterminate(group: ModulePermissionGroup): boolean {
    const selected = group.permissions.filter((p) => this.selectedPermissionIds().includes(p.id)).length;
    return selected > 0 && selected < group.permissions.length;
  }

  toggleGroup(group: ModulePermissionGroup, checked: boolean): void {
    const set = new Set(this.selectedPermissionIds());
    for (const p of group.permissions) {
      checked ? set.add(p.id) : set.delete(p.id);
    }
    this.selectedPermissionIds.set([...set]);
  }

  handleSubmit(): void {
    this.touched.set(true);
    if (!this.isValid()) return;

    this.create.emit({
      nombre: this.nombre().trim(),
      permisoIds: this.selectedPermissionIds(),
    });
  }

  handleCancel(): void {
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
}
