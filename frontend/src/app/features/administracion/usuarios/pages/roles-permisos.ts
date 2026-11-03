import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { RouterModule } from '@angular/router';
import { forkJoin } from 'rxjs';
import { MessageService } from 'primeng/api';
import { rolLabel } from '@core/permissions/role.model';
import { PermisoResponse, RolResponse, UpsertRolRequest } from '../models/rol.model';
import { UsuarioResponse } from '@shared/models/usuario.model';
import { RolesService } from '../services/roles.service';
import { UsuariosService } from '../services/usuarios.service';
import { NuevoRolModal } from '../components/nuevo-rol-modal';
import { PermisosModal } from '../components/permisos-modal';

export interface RolTableItem {
  id: number;
  nombre: string;
  descripcion: string;
  userCount: number;
  isSystem: boolean;
  isAdmin: boolean;
  badgeClass: string;
  permisos: PermisoResponse[];
}

@Component({
  selector: 'app-roles-permisos',
  standalone: true,
  imports: [CommonModule, RouterModule, PermisosModal, NuevoRolModal],
  templateUrl: './roles-permisos.html',
})
export class RolesPermisos implements OnInit {
  private readonly rolesService = inject(RolesService);
  private readonly usuariosService = inject(UsuariosService);
  private readonly messageService = inject(MessageService);

  protected readonly etiquetaRol = rolLabel;
  readonly roles = signal<RolResponse[]>([]);
  readonly permissionsCatalog = signal<PermisoResponse[]>([]);
  readonly users = signal<UsuarioResponse[]>([]);

  readonly loading = signal(false);
  readonly savingPermissions = signal(false);
  readonly creatingRole = signal(false);

  readonly errorMessage = signal<string | null>(null);
  readonly modalErrorMessage = signal<string | null>(null);

  // Modales
  readonly isPermissionsModalOpen = signal(false);
  readonly selectedRoleForPermissions = signal<RolResponse | null>(null);
  readonly selectedRoleIsSystem = signal(false);

  readonly isNewRoleModalOpen = signal(false);

  // Menú contextual desplegable (3 puntos)

  private readonly systemRoleNames = new Set([
    'ADMINISTRADOR',
    'PLANIFICADOR',
    'COMPRADOR',
    'ALMACENERO',
    'JEFE_PRODUCCION',
  ]);

  readonly tableItems = computed<RolTableItem[]>(() => {
    const roleList = this.roles();
    const userList = this.users();

    return roleList.map((r) => {
      const userCount = userList.filter((u) => u.roles?.includes(r.nombre)).length;
      const isSystem = this.systemRoleNames.has(r.nombre);
      const isAdmin = r.nombre === 'ADMINISTRADOR';

      return {
        id: r.id,
        nombre: r.nombre,
        descripcion: this.getRoleDescription(r.nombre),
        userCount,
        isSystem,
        isAdmin,
        badgeClass: this.getRoleBadgeClass(r.nombre),
        permisos: r.permisos,
      };
    });
  });

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    forkJoin({
      roles: this.rolesService.getRoles(),
      permissions: this.rolesService.getPermissions(),
      users: this.usuariosService.getUsuarios(),
    }).subscribe({
      next: ({ roles, permissions, users }) => {
        this.roles.set(roles ?? []);
        this.permissionsCatalog.set(permissions ?? []);
        this.users.set(users ?? []);
        this.loading.set(false);
      },
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(this.extractErrorMessage(err, 'No se pudieron cargar los roles y permisos.'));
      },
    });
  }

  // --- Eliminar rol: se confirma en la misma fila, nombrando el rol ---
  readonly rolAEliminar = signal<number | null>(null);
  readonly eliminandoRol = signal(false);

  eliminarRol(item: RolTableItem): void {
    this.eliminandoRol.set(true);
    this.errorMessage.set(null);
    this.rolesService.deleteRole(item.id).subscribe({
      next: () => {
        this.eliminandoRol.set(false);
        this.rolAEliminar.set(null);
        this.roles.update((list) => list.filter((r) => r.id !== item.id));
        this.showSuccess(`Rol ${rolLabel(item.nombre)} eliminado.`);
      },
      error: (err) => {
        this.eliminandoRol.set(false);
        this.rolAEliminar.set(null);
        this.errorMessage.set(this.extractErrorMessage(err, 'No se pudo eliminar el rol.'));
      },
    });
  }

  // --- Permisos Modal ---
  openPermissions(item: RolTableItem): void {
    const rawRole = this.roles().find((r) => r.id === item.id) ?? {
      id: item.id,
      nombre: item.nombre,
      permisos: item.permisos,
    };
    this.selectedRoleForPermissions.set(rawRole);
    this.selectedRoleIsSystem.set(item.isSystem);
    this.modalErrorMessage.set(null);
    this.isPermissionsModalOpen.set(true);
  }

  closePermissionsModal(): void {
    this.isPermissionsModalOpen.set(false);
    this.selectedRoleForPermissions.set(null);
    this.selectedRoleIsSystem.set(false);
    this.modalErrorMessage.set(null);
  }

  saveRolePermissions(request: UpsertRolRequest): void {
    const current = this.selectedRoleForPermissions();
    if (!current) return;

    this.savingPermissions.set(true);
    this.modalErrorMessage.set(null);

    this.rolesService.updateRole(current.id, request).subscribe({
      next: (updated) => {
        this.savingPermissions.set(false);
        this.roles.update((list) => list.map((r) => (r.id === updated.id ? updated : r)));
        this.closePermissionsModal();
        this.showSuccess(`Permisos del rol ${rolLabel(updated.nombre)} actualizados correctamente.`);
      },
      error: (err) => {
        this.savingPermissions.set(false);
        this.modalErrorMessage.set(this.extractErrorMessage(err, 'No se pudieron actualizar los permisos del rol.'));
      },
    });
  }

  // --- Nuevo Rol Modal ---
  openNewRole(): void {
    this.modalErrorMessage.set(null);
    this.isNewRoleModalOpen.set(true);
  }

  closeNewRoleModal(): void {
    this.isNewRoleModalOpen.set(false);
    this.modalErrorMessage.set(null);
  }

  createRole(request: UpsertRolRequest): void {
    this.creatingRole.set(true);
    this.modalErrorMessage.set(null);

    this.rolesService.createRole(request).subscribe({
      next: (created) => {
        this.creatingRole.set(false);
        this.roles.update((list) => [...list, created].sort((a, b) => a.nombre.localeCompare(b.nombre)));
        this.closeNewRoleModal();
        this.showSuccess(`Rol ${rolLabel(created.nombre)} creado correctamente.`);
      },
      error: (err) => {
        this.creatingRole.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo crear el rol',
          detail: this.extractErrorMessage(err, 'No se pudo crear el nuevo rol.'),
          life: 6000,
        });
      },
    });
  }

  // --- Helpers ---
  private extractErrorMessage(err: any, fallback: string): string {
    if (err?.error?.message) {
      return err.error.message;
    }
    if (err?.status === 403) {
      return 'No tienes permisos de Administrador para realizar esta acción.';
    }
    if (err?.status === 401) {
      return 'Sesión expirada o no autorizada.';
    }
    if (err?.status === 404) {
      return 'Recurso no encontrado en el servidor.';
    }
    if (err?.status === 409) {
      return 'Conflicto: Ya existe un registro con ese nombre.';
    }
    if (err?.status >= 500) {
      return 'Error interno en el servidor. Por favor intenta más tarde.';
    }
    return fallback;
  }

  private showSuccess(detail: string): void {
    this.messageService.add({ severity: 'success', summary: 'Éxito', detail, life: 4000 });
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

  getRoleDescription(name: string): string {
    const map: Record<string, string> = {
      ADMINISTRADOR: 'Acceso total a la configuración, auditoría, usuarios y todos los módulos operativos.',
      PLANIFICADOR: 'Gestión de artículos, listas de materiales (BOM), parámetros de planificación y MPS.',
      COMPRADOR: 'Gestión de proveedores, solicitudes de compra y órdenes de compra de materiales.',
      ALMACENERO: 'Control de almacenes, ubicaciones físicas, saldos, movimientos y kardex.',
      JEFE_PRODUCCION: 'Supervisión de pedidos, órdenes de producción, consumos y capacidad de promesa (ATP).',
    };
    return map[name] ?? 'Rol personalizado con permisos específicos configurados por el administrador.';
  }
}
