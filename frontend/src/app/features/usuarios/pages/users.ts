import { CommonModule } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import {
  CreateUsuarioRequest,
  ROLES_CATALOGO,
  UpdateUsuarioRequest,
  UsuarioResponse,
} from '../models/usuario.model';
import { UsuariosService } from '../services/usuarios.service';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterModule],
  templateUrl: './users.html',
})
export class Users implements OnInit {
  private readonly usuariosService = inject(UsuariosService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly selected = signal<UsuarioResponse | null>(null);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly searchTerm = signal('');
  readonly roleFilter = signal('');
  readonly statusFilter = signal<'TODOS' | 'ACTIVOS' | 'INACTIVOS'>('TODOS');

  readonly showModal = signal(false);
  readonly isEditing = signal(false);
  readonly editingId = signal<number | null>(null);

  readonly rolesCatalogo = ROLES_CATALOGO;

  formNombre = '';
  formApellido = '';
  formEmail = '';
  formTelefono = '';
  formPassword = '';
  formPasswordConfirmation = '';
  formActivo = true;
  formRolIds: number[] = [2];

  readonly filtrados = computed(() => {
    const q = this.searchTerm().toLowerCase().trim();
    const role = this.roleFilter();
    const status = this.statusFilter();
    return this.usuarios().filter((u) => {
      const matchesSearch = !q ||
        u.nombre.toLowerCase().includes(q) ||
        u.apellido.toLowerCase().includes(q) ||
        u.email.toLowerCase().includes(q) ||
        (u.telefono ?? '').toLowerCase().includes(q) ||
        (u.roles || []).some((r) => r.toLowerCase().includes(q));
      const matchesRole = !role || (u.roles || []).includes(role);
      const matchesStatus = status === 'TODOS' ||
        (status === 'ACTIVOS' && u.activo) ||
        (status === 'INACTIVOS' && !u.activo);
      return matchesSearch && matchesRole && matchesStatus;
    });
  });

  ngOnInit(): void {
    this.cargar();
  }

  flashSuccess(msg: string): void {
    this.successMessage.set(msg);
    setTimeout(() => this.successMessage.set(null), 3500);
  }

  cargar(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.usuariosService.getUsuarios().subscribe({
      next: (data) => {
        this.usuarios.set(data ?? []);
        const sel = this.selected();
        if (sel) {
          this.selected.set(data.find((u) => u.id === sel.id) ?? null);
        }
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err.error?.message || 'No se pudo cargar el listado de usuarios.');
        this.loading.set(false);
      },
    });
  }

  select(user: UsuarioResponse): void {
    this.selected.set(user);
  }

  closeDetalle(): void {
    this.selected.set(null);
  }

  abrirCrear(): void {
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formNombre = '';
    this.formApellido = '';
    this.formEmail = '';
    this.formTelefono = '';
    this.formPassword = '';
    this.formPasswordConfirmation = '';
    this.formActivo = true;
    this.formRolIds = [2];
    this.showModal.set(true);
  }

  abrirEditar(user: UsuarioResponse): void {
    this.isEditing.set(true);
    this.editingId.set(user.id);
    this.formNombre = user.nombre;
    this.formApellido = user.apellido;
    this.formEmail = user.email;
    this.formTelefono = user.telefono ?? '';
    this.formPassword = '';
    this.formPasswordConfirmation = '';
    this.formActivo = user.activo;
    this.formRolIds = this.rolesCatalogo
      .filter((role) => user.roles?.includes(role.nombre))
      .map((role) => role.id);
    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  guardar(): void {
    if (!this.formNombre.trim() || !this.formApellido.trim()) {
      alert('Nombre y apellido son obligatorios.');
      return;
    }

    if (!this.formEmail.trim()) {
      alert('El email es obligatorio.');
      return;
    }

    const changingPassword = this.formPassword.length > 0 || this.formPasswordConfirmation.length > 0;
    if ((!this.isEditing() || changingPassword) && this.formPassword.length < 8) {
      alert('La contraseña debe tener al menos 8 caracteres.');
      return;
    }
    if ((!this.isEditing() || changingPassword) && this.formPassword !== this.formPasswordConfirmation) {
      alert('La contraseña y su confirmación no coinciden.');
      return;
    }
    if (this.formRolIds.length === 0) {
      alert('Selecciona al menos un rol.');
      return;
    }

    this.saving.set(true);

    if (this.isEditing() && this.editingId()) {
      const payload: UpdateUsuarioRequest = {
        nombre: this.formNombre.trim(),
        apellido: this.formApellido.trim(),
        email: this.formEmail.trim(),
        telefono: this.formTelefono.trim() || undefined,
        ...(changingPassword ? {
          password: this.formPassword,
          passwordConfirmation: this.formPasswordConfirmation,
        } : {}),
        activo: this.formActivo,
        rolIds: this.formRolIds,
      };

      this.usuariosService.updateUsuario(this.editingId()!, payload).subscribe({
        next: (updated) => {
          this.saving.set(false);
          this.cerrarModal();
          if (String(updated.id) === this.auth.currentUser()?.id) {
            alert('Tus datos fueron actualizados. Inicia sesión nuevamente con tus credenciales nuevas.');
            this.auth.logout();
            void this.router.navigateByUrl('/login');
            return;
          }
          this.selected.set(updated);
          this.flashSuccess('Usuario actualizado.');
          this.cargar();
        },
        error: (err) => {
          alert(err.error?.message || 'No se pudo actualizar el usuario.');
          this.saving.set(false);
        },
      });
      return;
    }

    const createPayload: CreateUsuarioRequest = {
      nombre: this.formNombre.trim(),
      apellido: this.formApellido.trim(),
      email: this.formEmail.trim(),
      telefono: this.formTelefono.trim() || undefined,
      password: this.formPassword,
      passwordConfirmation: this.formPasswordConfirmation,
      rolIds: this.formRolIds,
    };

    this.usuariosService.createUsuario(createPayload).subscribe({
      next: (created) => {
        this.saving.set(false);
        this.cerrarModal();
        this.selected.set(created);
        this.flashSuccess('Usuario creado.');
        this.cargar();
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo crear el usuario.');
        this.saving.set(false);
      },
    });
  }

  desactivar(user: UsuarioResponse): void {
    if (!confirm(`¿Desactivar al usuario ${user.email}?`)) return;

    this.usuariosService.disableUsuario(user.id).subscribe({
      next: () => {
        this.flashSuccess(`Usuario ${user.email} desactivado.`);
        this.cargar();
      },
      error: (err) => {
        alert(err.error?.message || 'No se pudo desactivar el usuario.');
      },
    });
  }

  formatRoles(roles: string[] | undefined): string {
    if (!roles?.length) return '—';
    return roles
      .map((r) => this.rolesCatalogo.find((c) => c.nombre === r)?.label ?? r)
      .join(', ');
  }

  isFormRoleSelected(roleId: number): boolean {
    return this.formRolIds.includes(roleId);
  }

  toggleFormRole(roleId: number, checked: boolean): void {
    const roles = new Set(this.formRolIds);
    checked ? roles.add(roleId) : roles.delete(roleId);
    this.formRolIds = [...roles];
  }
}
