import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { UsuarioResponse } from '../usuarios/models/usuario.model';
import { UsuariosService } from '../usuarios/services/usuarios.service';
import { RolResponse } from './models/rol.model';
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
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly roleDrafts = signal<Record<number, number[]>>({});
  readonly selectedRoleId = signal<number | null>(null);
  readonly loading = signal(false);
  readonly savingUserId = signal<number | null>(null);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly searchTerm = signal('');

  readonly selectedRole = computed(() =>
    this.roles().find((role) => role.id === this.selectedRoleId()) ?? null,
  );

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
      usuarios: this.usuariosService.getUsuarios(),
    }).subscribe({
      next: ({ roles, usuarios }) => {
        this.roles.set(roles);
        this.usuarios.set(usuarios);
        this.selectedRoleId.set(this.selectedRoleId() ?? roles[0]?.id ?? null);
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
        this.successMessage.set(`Roles de ${updated.nombre} ${updated.apellido} actualizados.`);
        setTimeout(() => this.successMessage.set(null), 3500);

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
}
