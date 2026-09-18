import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { UsuarioResponse } from '../usuarios/models/usuario.model';
import { UsuariosService } from '../usuarios/services/usuarios.service';
import { PermisoResponse, RolResponse } from './models/rol.model';
import { RolesService } from './services/roles.service';

@Component({
  selector: 'app-roles-permisos',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './roles-permisos.html',
})
export class RolesPermisos implements OnInit {
  private readonly rolesService = inject(RolesService);
  private readonly usuariosService = inject(UsuariosService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly roles = signal<RolResponse[]>([]);
  readonly allPermissions = signal<PermisoResponse[]>([]);
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly roleDrafts = signal<Record<number, number[]>>({});
  readonly selectedRoleId = signal<number | null>(null);
  readonly loading = signal(false);
  readonly savingUserId = signal<number | null>(null);
  readonly savingRole = signal(false);
  readonly creatingRole = signal(false);
  readonly showCreateRole = signal(false);
  readonly editRoleName = signal('');
  readonly editPermissionIds = signal<number[]>([]);
  readonly createRoleName = signal('');
  readonly createPermissionIds = signal<number[]>([]);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly searchTerm = signal('');

  readonly selectedRole = computed(() =>
    this.roles().find((role) => role.id === this.selectedRoleId()) ?? null,
  );

  readonly groupedPermissions = computed(() => {
    const groups = new Map<string, PermisoResponse[]>();
    for (const permission of this.allPermissions()) {
      const current = groups.get(permission.modulo) ?? [];
      current.push(permission);
      groups.set(permission.modulo, current);
    }
    return [...groups.entries()].map(([module, permissions]) => ({ module, permissions }));
  });

  readonly filteredUsers = computed(() => {
    const query = this.searchTerm().trim().toLowerCase();
    if (!query) return this.usuarios();
    return this.usuarios().filter((user) =>
      `${user.nombre} ${user.apellido} ${user.email}`.toLowerCase().includes(query),
    );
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
      usuarios: this.usuariosService.getUsuarios(),
    }).subscribe({
      next: ({ roles, permissions, usuarios }) => {
        this.roles.set(roles);
        this.allPermissions.set(permissions);
        this.usuarios.set(usuarios);
        const selectedId = roles.some((role) => role.id === this.selectedRoleId())
          ? this.selectedRoleId()
          : roles[0]?.id ?? null;
        this.selectRole(selectedId);
        this.roleDrafts.set(Object.fromEntries(
          usuarios.map((user) => [
            user.id,
            roles.filter((role) => user.roles.includes(role.nombre)).map((role) => role.id),
          ]),
        ));
        this.loading.set(false);
      },
      error: (error) => {
        this.errorMessage.set(error.error?.message || 'No se pudieron cargar los roles y usuarios.');
        this.loading.set(false);
      },
    });
  }

  roleLabel(name: string): string {
    return name.replaceAll('_', ' ').toLowerCase().replace(/(^|\s)\S/g, (letter) => letter.toUpperCase());
  }

  permissionLabel(action: string): string {
    const labels: Record<string, string> = {
      CREAR: 'Crear',
      EDITAR: 'Editar',
      DESACTIVAR: 'Desactivar',
      CONSULTAR: 'Consultar',
    };
    return labels[action] ?? this.roleLabel(action);
  }

  selectRole(roleId: number | null): void {
    this.selectedRoleId.set(roleId);
    const role = this.roles().find((item) => item.id === roleId);
    this.editRoleName.set(role?.nombre ?? '');
    this.editPermissionIds.set(role?.permisos.map((permission) => permission.id) ?? []);
  }

  isSystemRole(role: RolResponse): boolean {
    return ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'ALMACENERO', 'JEFE_PRODUCCION']
      .includes(role.nombre);
  }

  isAdminRole(role: RolResponse | null): boolean {
    return role?.nombre === 'ADMINISTRADOR';
  }

  isEditPermissionSelected(permissionId: number): boolean {
    return this.editPermissionIds().includes(permissionId);
  }

  isCreatePermissionSelected(permissionId: number): boolean {
    return this.createPermissionIds().includes(permissionId);
  }

  toggleEditPermission(permissionId: number, checked: boolean): void {
    this.editPermissionIds.update((ids) => this.toggleId(ids, permissionId, checked));
  }

  toggleCreatePermission(permissionId: number, checked: boolean): void {
    this.createPermissionIds.update((ids) => this.toggleId(ids, permissionId, checked));
  }

  hasRoleChanges(role: RolResponse): boolean {
    const originalIds = role.permisos.map((permission) => permission.id).sort((a, b) => a - b);
    const editedIds = [...this.editPermissionIds()].sort((a, b) => a - b);
    return this.editRoleName().trim() !== role.nombre
      || originalIds.join(',') !== editedIds.join(',');
  }

  saveSelectedRole(role: RolResponse): void {
    if (this.isAdminRole(role)) return;
    if (!this.editRoleName().trim()) {
      this.errorMessage.set('Escribe un nombre para el rol.');
      return;
    }
    if (this.editPermissionIds().length === 0) {
      this.errorMessage.set('Selecciona al menos un permiso para evitar dejar el rol sin acceso.');
      return;
    }

    const previousName = role.nombre;
    this.savingRole.set(true);
    this.errorMessage.set(null);
    this.rolesService.updateRole(role.id, {
      nombre: this.editRoleName(),
      permisoIds: this.editPermissionIds(),
    }).subscribe({
      next: (updated) => {
        this.roles.update((roles) => roles.map((item) => item.id === updated.id ? updated : item));
        if (previousName !== updated.nombre) {
          this.usuarios.update((users) => users.map((user) => ({
            ...user,
            roles: user.roles.map((name) => name === previousName ? updated.nombre : name),
          })));
        }
        this.selectRole(updated.id);
        this.savingRole.set(false);
        this.showSuccess(`Rol ${this.roleLabel(updated.nombre)} actualizado sin modificar sus usuarios.`);
      },
      error: (error) => {
        this.savingRole.set(false);
        this.errorMessage.set(error.error?.message || 'No se pudo actualizar el rol.');
      },
    });
  }

  openCreateRole(): void {
    this.createRoleName.set('');
    this.createPermissionIds.set([]);
    this.errorMessage.set(null);
    this.showCreateRole.set(true);
  }

  cancelCreateRole(): void {
    this.showCreateRole.set(false);
    this.createRoleName.set('');
    this.createPermissionIds.set([]);
  }

  createRole(): void {
    if (!this.createRoleName().trim()) {
      this.errorMessage.set('Escribe un nombre para el nuevo rol.');
      return;
    }
    if (this.createPermissionIds().length === 0) {
      this.errorMessage.set('Selecciona al menos un permiso para el nuevo rol.');
      return;
    }

    this.creatingRole.set(true);
    this.errorMessage.set(null);
    this.rolesService.createRole({
      nombre: this.createRoleName(),
      permisoIds: this.createPermissionIds(),
    }).subscribe({
      next: (created) => {
        this.roles.update((roles) => [...roles, created].sort((a, b) => a.nombre.localeCompare(b.nombre)));
        this.creatingRole.set(false);
        this.cancelCreateRole();
        this.selectRole(created.id);
        this.showSuccess(`Rol ${this.roleLabel(created.nombre)} creado correctamente.`);
      },
      error: (error) => {
        this.creatingRole.set(false);
        this.errorMessage.set(error.error?.message || 'No se pudo crear el rol.');
      },
    });
  }

  isAssigned(userId: number, roleId: number): boolean {
    return (this.roleDrafts()[userId] ?? []).includes(roleId);
  }

  toggleRole(userId: number, roleId: number, checked: boolean): void {
    const drafts = { ...this.roleDrafts() };
    const current = new Set(drafts[userId] ?? []);
    checked ? current.add(roleId) : current.delete(roleId);
    drafts[userId] = [...current];
    this.roleDrafts.set(drafts);
  }

  hasChanges(user: UsuarioResponse): boolean {
    const original = this.roles()
      .filter((role) => user.roles.includes(role.nombre))
      .map((role) => role.id)
      .sort((a, b) => a - b);
    const draft = [...(this.roleDrafts()[user.id] ?? [])].sort((a, b) => a - b);
    return original.join(',') !== draft.join(',');
  }

  saveRoles(user: UsuarioResponse): void {
    const roleIds = this.roleDrafts()[user.id] ?? [];
    if (roleIds.length === 0) {
      alert('Selecciona al menos un rol para el usuario.');
      return;
    }

    this.savingUserId.set(user.id);
    this.usuariosService.updateRoles(user.id, roleIds).subscribe({
      next: (updated) => {
        this.savingUserId.set(null);
        this.usuarios.update((users) => users.map((item) => item.id === updated.id ? updated : item));
        this.showSuccess(`Roles de ${updated.nombre} ${updated.apellido} actualizados.`);

        if (String(updated.id) === this.auth.currentUser()?.id) {
          alert('Tus roles cambiaron. Inicia sesión nuevamente para aplicar los permisos actualizados.');
          this.auth.logout();
          void this.router.navigateByUrl('/login');
        }
      },
      error: (error) => {
        this.savingUserId.set(null);
        alert(error.error?.message || 'No se pudieron actualizar los roles.');
      },
    });
  }

  private toggleId(ids: number[], id: number, checked: boolean): number[] {
    const updated = new Set(ids);
    checked ? updated.add(id) : updated.delete(id);
    return [...updated];
  }

  private showSuccess(message: string): void {
    this.successMessage.set(message);
    setTimeout(() => this.successMessage.set(null), 3500);
  }
}
