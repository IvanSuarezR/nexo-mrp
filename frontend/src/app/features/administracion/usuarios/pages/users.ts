import { HttpErrorResponse } from '@angular/common/http';
import { DatePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterModule } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { DialogModule } from 'primeng/dialog';
import { PaginatorModule, PaginatorState } from 'primeng/paginator';
import { SelectModule } from 'primeng/select';
import { SkeletonModule } from 'primeng/skeleton';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import {
  CreateUsuarioRequest,
  UpdateUsuarioRequest,
  UsuarioResponse,
} from '@shared/models/usuario.model';
import { SuscripcionResumenResponse } from '@shared/models/suscripcion-resumen.model';
import { RolResponse } from '../models/rol.model';
import { RolesService } from '../services/roles.service';
import { UsuariosService } from '../services/usuarios.service';
import { getRoleBadgeClass, rolLabel } from '../utils/rol-labels';
import { FocoDeDialogo } from '@shared/utils/foco-dialogo';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [
    DatePipe,
    FormsModule,
    RouterModule,
    SelectModule,
    DialogModule,
    PaginatorModule,
    TooltipModule,
    SkeletonModule,
  ],
  templateUrl: './users.html',
})
export class Users implements OnInit {
  private readonly usuariosService = inject(UsuariosService);
  private readonly rolesService = inject(RolesService);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  readonly pageSize = 10;

  /** El Super Admin administra aquí las cuentas de plataforma; el Admin, los usuarios de su empresa. */
  readonly esSuperAdmin = this.auth.esSuperAdmin;

  // Permisos granulares (ADMINISTRADOR siempre tiene permiso garantizado en hasPermission)
  readonly canCrear = computed(
    () => this.esSuperAdmin() || this.auth.hasPermission(Permissions.SEGURIDAD_CREAR),
  );
  readonly canEditar = computed(
    () => this.esSuperAdmin() || this.auth.hasPermission(Permissions.SEGURIDAD_EDITAR),
  );
  readonly canDesactivar = computed(
    () => this.esSuperAdmin() || this.auth.hasPermission(Permissions.SEGURIDAD_DESACTIVAR),
  );

  // Estado reactivo con señales
  readonly usuarios = signal<UsuarioResponse[]>([]);
  readonly roles = signal<RolResponse[]>([]);
  readonly selected = signal<UsuarioResponse | null>(null);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly errorMessage = signal<string | null>(null);

  // Cuotas de suscripción SaaS del Tenant
  readonly suscripcion = signal<SuscripcionResumenResponse | null>(null);
  readonly usuariosConsumo = computed(() => this.suscripcion()?.usuarios ?? null);
  readonly limiteAlcanzado = computed(() => {
    const u = this.usuariosConsumo();
    if (!u || u.ilimitado || u.limite === null) return false;
    return u.usados >= u.limite;
  });
  readonly porcentajeUso = computed(() => {
    const u = this.usuariosConsumo();
    if (!u || !u.limite || u.ilimitado) return 0;
    return Math.min(100, Math.round((u.usados / u.limite) * 100));
  });

  // Filtros
  readonly searchTerm = signal('');
  readonly roleFilter = signal('');
  readonly statusFilter = signal<'TODOS' | 'ACTIVOS' | 'INACTIVOS'>('TODOS');
  readonly first = signal(0);

  // Modales
  readonly showModal = signal(false);
  readonly showDetalleModal = signal(false);
  readonly isEditing = signal(false);
  readonly editingId = signal<number | null>(null);

  // Opciones para filtros
  readonly roleOptions = computed(() => [
    { label: 'Todos los roles', value: '' },
    ...this.roles().map((r) => ({ label: rolLabel(r.nombre), value: r.nombre })),
  ]);

  readonly formRoleOptions = computed(() =>
    this.roles().map((r) => ({ label: rolLabel(r.nombre), value: r.id })),
  );

  readonly statusOptions = [
    { label: 'Todos los estados', value: 'TODOS' },
    { label: 'Activo', value: 'ACTIVOS' },
    { label: 'Inactivo', value: 'INACTIVOS' },
  ];

  // Campos del formulario
  formNombre = '';
  formApellido = '';
  formEmail = '';
  formTelefono = '';
  formPassword = '';
  formPasswordConfirmation = '';
  formActivo = true;
  formRolIds: number[] = [];

  // Filtrado reactivo en el frontend (el backend entrega la lista completa)
  readonly filtrados = computed(() => {
    const q = this.searchTerm().toLowerCase().trim();
    const role = this.roleFilter();
    const status = this.statusFilter();
    return this.usuarios().filter((u) => {
      const matchesSearch =
        !q ||
        u.nombre.toLowerCase().includes(q) ||
        u.apellido.toLowerCase().includes(q) ||
        u.email.toLowerCase().includes(q) ||
        (u.telefono ?? '').toLowerCase().includes(q) ||
        (u.roles || []).some((r) => r.toLowerCase().includes(q));
      const matchesRole = !role || (u.roles || []).includes(role);
      const matchesStatus =
        status === 'TODOS' ||
        (status === 'ACTIVOS' && u.activo) ||
        (status === 'INACTIVOS' && !u.activo);
      return matchesSearch && matchesRole && matchesStatus;
    });
  });

  // Paginación reactiva en el frontend
  readonly paginados = computed(() =>
    this.filtrados().slice(this.first(), this.first() + this.pageSize),
  );

  ngOnInit(): void {
    this.cargarRoles();
    this.cargar();
    this.cargarSuscripcion();
  }

  cargarSuscripcion(): void {
    // Las cuentas de plataforma no consumen el cupo de usuarios de ningún plan.
    if (this.esSuperAdmin()) {
      return;
    }
    this.usuariosService.getSuscripcion().subscribe({
      next: (sub) => this.suscripcion.set(sub),
      error: () => {},
    });
  }

  nivelLabel(nivel: UsuarioResponse['nivel']): string {
    switch (nivel) {
      case 'SUPER_ADMIN':
        return 'Super Admin';
      case 'ADMIN':
        return 'Admin';
      default:
        return 'Usuario';
    }
  }

  nivelClass(nivel: UsuarioResponse['nivel']): string {
    switch (nivel) {
      case 'SUPER_ADMIN':
        return 'bg-violet-50 text-violet-700 border-violet-200';
      case 'ADMIN':
        return 'bg-blue-50 text-blue-700 border-blue-200';
      default:
        return 'bg-slate-50 text-slate-600 border-slate-200';
    }
  }

  setSearch(value: string): void {
    this.searchTerm.set(value);
    this.first.set(0);
  }

  setRoleFilter(value: string): void {
    this.roleFilter.set(value ?? '');
    this.first.set(0);
  }

  setStatusFilter(value: 'TODOS' | 'ACTIVOS' | 'INACTIVOS'): void {
    this.statusFilter.set(value ?? 'TODOS');
    this.first.set(0);
  }

  onPageChange(event: PaginatorState): void {
    this.first.set(event.first ?? 0);
  }

  cargarRoles(): void {
    this.rolesService.getRoles().subscribe({
      next: (data) => this.roles.set(data ?? []),
      error: (err) => this.toastError('No se pudieron cargar los roles', err),
    });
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
        if (this.first() >= this.filtrados().length) this.first.set(0);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(this.backendMessage(err, 'No se pudo cargar el listado de usuarios.'));
        this.loading.set(false);
      },
    });
    this.cargarSuscripcion();
  }

  // Detalle flotante modal (Requisito 5b)
  verDetalle(user: UsuarioResponse): void {
    this.selected.set(user);
    this.showDetalleModal.set(true);
  }

  cerrarDetalleModal(): void {
    this.showDetalleModal.set(false);
  }

  editarDesdeDetalle(user: UsuarioResponse): void {
    this.cerrarDetalleModal();
    this.abrirEditar(user);
  }

  isRolSelected(rolId: number): boolean {
    return this.formRolIds.includes(rolId);
  }

  toggleRol(rolId: number): void {
    if (this.isRolSelected(rolId)) {
      this.formRolIds = this.formRolIds.filter((id) => id !== rolId);
    } else {
      this.formRolIds = [...this.formRolIds, rolId];
    }
  }

  // Modal de creación / edición
  abrirCrear(): void {
    if (!this.canCrear()) return;
    if (this.limiteAlcanzado()) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Límite de usuarios alcanzado',
        detail: 'Has alcanzado la cantidad máxima de usuarios permitida por tu plan. Mejora tu suscripción para agregar más.',
      });
      return;
    }
    this.isEditing.set(false);
    this.editingId.set(null);
    this.formNombre = '';
    this.formApellido = '';
    this.formEmail = '';
    this.formTelefono = '';
    this.formPassword = '';
    this.formPasswordConfirmation = '';
    this.formActivo = true;
    const defaultRol = this.roles().find((r) => r.nombre === 'PLANIFICADOR') ?? this.roles()[0];
    this.formRolIds = defaultRol ? [defaultRol.id] : [];
    this.showModal.set(true);
  }

  abrirEditar(user: UsuarioResponse): void {
    if (!this.canEditar()) return;
    this.isEditing.set(true);
    this.editingId.set(user.id);
    this.formNombre = user.nombre;
    this.formApellido = user.apellido;
    this.formEmail = user.email;
    this.formTelefono = user.telefono ?? '';
    this.formPassword = '';
    this.formPasswordConfirmation = '';
    this.formActivo = user.activo;
    // Asignar todos los IDs de roles asociados al usuario
    this.formRolIds = this.roles()
      .filter((role) => user.roles?.includes(role.nombre))
      .map((role) => role.id);
    this.showModal.set(true);
  }

  cerrarModal(): void {
    this.showModal.set(false);
  }

  guardar(): void {
    if (this.saving()) return;

    const invalid = this.validarFormulario();
    if (invalid) {
      this.messageService.add({ severity: 'warn', summary: 'Revisa el formulario', detail: invalid });
      return;
    }

    this.saving.set(true);

    if (this.isEditing() && this.editingId()) {
      const payload: UpdateUsuarioRequest = {
        nombre: this.formNombre.trim(),
        apellido: this.formApellido.trim(),
        email: this.formEmail.trim(),
        telefono: this.formTelefono.trim() || undefined,
        activo: this.formActivo,
        rolIds: this.formRolIds,
        ...(this.formPassword
          ? { password: this.formPassword, passwordConfirmation: this.formPasswordConfirmation }
          : {}),
      };

      this.usuariosService.updateUsuario(this.editingId()!, payload).subscribe({
        next: (updated) => {
          this.saving.set(false);
          this.cerrarModal();
          if (this.isCurrentUser(updated)) {
            const previousEmail = this.auth.currentUser()?.email;
            if (previousEmail && previousEmail.toLowerCase() !== updated.email.toLowerCase()) {
              this.messageService.add({
                severity: 'info',
                summary: 'Correo actualizado',
                detail: 'Inicia sesión nuevamente con tu nuevo correo electrónico.',
              });
              this.auth.logout();
              void this.router.navigateByUrl('/login');
              return;
            }
            this.messageService.add({
              severity: 'info',
              summary: 'Sesión actualizada',
              detail: 'Tus datos de cuenta fueron actualizados con éxito.',
            });
          } else {
            this.messageService.add({
              severity: 'success',
              summary: 'Usuario actualizado',
              detail: `${updated.nombre} ${updated.apellido} (${updated.email})`,
            });
          }
          this.selected.set(updated);
          this.cargar();
        },
        error: (err) => {
          this.toastError('No se pudo actualizar el usuario', err);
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
        this.messageService.add({
          severity: 'success',
          summary: 'Usuario creado',
          detail: `${created.nombre} ${created.apellido} (${created.email})`,
        });
        this.cargar();
      },
      error: (err) => {
        this.toastError('No se pudo crear el usuario', err);
        this.saving.set(false);
      },
    });
  }

  // Desactivación lógica (DELETE /api/users/{id})
  desactivar(user: UsuarioResponse): void {
    if (this.isCurrentUser(user)) {
      this.messageService.add({
        severity: 'warn',
        summary: 'Acción no permitida',
        detail: 'No puedes desactivar tu propia cuenta.',
      });
      return;
    }

    this.confirmationService.confirm({
      header: 'Desactivar usuario',
      message: `¿Estás seguro de desactivar a "${user.nombre} ${user.apellido}" (${user.email})? El usuario no podrá acceder al sistema.`,
      icon: 'pi pi-exclamation-triangle',
      acceptButtonProps: { label: 'Desactivar', severity: 'danger' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        this.usuariosService.disableUsuario(user.id).subscribe({
          next: () => {
            this.messageService.add({
              severity: 'success',
              summary: 'Usuario desactivado',
              detail: user.email,
            });
            this.cargar();
            if (this.selected()?.id === user.id) {
              this.selected.update((curr) => (curr ? { ...curr, activo: false } : null));
            }
          },
          error: (err) => this.toastError('No se pudo desactivar el usuario', err),
        });
      },
    });
  }

  /** Enlace de recuperación generado para entregar a la persona. */
  /** Devuelve el foco al botón de la fila al cerrar el diálogo del enlace. */
  protected readonly foco = new FocoDeDialogo();
  readonly enlace = signal<{ email: string; enlace: string; venceEn: string } | null>(null);

  generarEnlace(user: UsuarioResponse): void {
    this.foco.recordar();
    this.usuariosService.enlaceRecuperacion(user.id).subscribe({
      next: (respuesta) => this.enlace.set({ email: user.email, ...respuesta }),
      error: (err) => this.toastError('No se pudo generar el enlace', err),
    });
  }

  copiarEnlace(): void {
    const enlace = this.enlace()?.enlace;
    if (!enlace) return;
    navigator.clipboard?.writeText(enlace).then(
      () => this.messageService.add({ severity: 'success', summary: 'Enlace copiado', life: 2000 }),
      () => this.messageService.add({ severity: 'warn', summary: 'Copia el enlace a mano', detail: 'El navegador no permitió copiarlo.' }),
    );
  }

  // Reactivación (PUT /api/users/{id} con activo: true)
  activar(user: UsuarioResponse): void {
    this.confirmationService.confirm({
      header: 'Activar usuario',
      message: `¿Deseas activar nuevamente al usuario "${user.nombre} ${user.apellido}" (${user.email})? Recuperará el acceso al sistema.`,
      icon: 'pi pi-check-circle',
      acceptButtonProps: { label: 'Activar', severity: 'primary' },
      rejectButtonProps: { label: 'Cancelar', severity: 'secondary', outlined: true },
      accept: () => {
        const rolIds = this.getRolIdsFromNames(user.roles || []);
        const payload: UpdateUsuarioRequest = {
          nombre: user.nombre,
          apellido: user.apellido,
          email: user.email,
          telefono: user.telefono ?? undefined,
          activo: true,
          rolIds: rolIds.length ? rolIds : [this.roles().find((r) => r.nombre === 'PLANIFICADOR')?.id ?? 1],
        };
        this.usuariosService.updateUsuario(user.id, payload).subscribe({
          next: (updated) => {
            this.messageService.add({
              severity: 'success',
              summary: 'Usuario activado',
              detail: `Se reactivó la cuenta de ${updated.email}.`,
            });
            this.cargar();
            if (this.selected()?.id === user.id) {
              this.selected.set(updated);
            }
          },
          error: (err) => this.toastError('No se pudo activar el usuario', err),
        });
      },
    });
  }

  // Utilidades de presentación
  isCurrentUser(user: UsuarioResponse): boolean {
    const current = this.auth.currentUser();
    if (!current) return false;
    return String(user.id) === current.id || user.email.toLowerCase() === current.email.toLowerCase();
  }

  getAvatarInitials(nombre: string, apellido: string): string {
    const n = (nombre || '').trim().charAt(0);
    const a = (apellido || '').trim().charAt(0);
    return (n + a).toUpperCase() || 'U';
  }

  getAvatarBg(nombre: string, apellido: string): string {
    const full = `${nombre} ${apellido}`;
    const colors = [
      'bg-blue-100 text-blue-700 border-blue-200',
      'bg-indigo-100 text-indigo-700 border-indigo-200',
      'bg-purple-100 text-purple-700 border-purple-200',
      'bg-pink-100 text-pink-700 border-pink-200',
      'bg-emerald-100 text-emerald-700 border-emerald-200',
      'bg-amber-100 text-amber-700 border-amber-200',
      'bg-cyan-100 text-cyan-700 border-cyan-200',
      'bg-teal-100 text-teal-700 border-teal-200',
    ];
    let hash = 0;
    for (let i = 0; i < full.length; i++) {
      hash = (hash << 5) - hash + full.charCodeAt(i);
      hash |= 0;
    }
    const idx = Math.abs(hash) % colors.length;
    return colors[idx];
  }

  getRoleClass(roleName: string): string {
    return getRoleBadgeClass(roleName);
  }

  getRoleLabel(roleName: string): string {
    return rolLabel(roleName);
  }

  private getRolIdsFromNames(roleNames: string[]): number[] {
    return this.roles()
      .filter((r) => roleNames.includes(r.nombre))
      .map((r) => r.id);
  }

  private validarFormulario(): string | null {
    if (!this.formNombre.trim() || !this.formApellido.trim()) {
      return 'Nombre y apellido son obligatorios.';
    }

    if (!this.isEditing()) {
      if (!this.formEmail.trim()) return 'El email es obligatorio.';
      if (!EMAIL_REGEX.test(this.formEmail.trim())) return 'El email no tiene un formato válido.';
      if (!this.formPassword || this.formPassword.length < 8) {
        return 'La contraseña debe tener al menos 8 caracteres.';
      }
    } else if (this.formEmail.trim() && !EMAIL_REGEX.test(this.formEmail.trim())) {
      return 'El email no tiene un formato válido.';
    }

    if (this.formPassword) {
      if (this.formPassword.length < 8) return 'La contraseña debe tener al menos 8 caracteres.';
      if (this.formPassword !== this.formPasswordConfirmation) {
        return 'La contraseña y su confirmación no coinciden.';
      }
    } else if (!this.isEditing() && !this.formPasswordConfirmation) {
      return 'La contraseña es obligatoria.';
    }

    if (!this.formRolIds.length) {
      return 'Debes seleccionar al menos un rol.';
    }
    return null;
  }

  private backendMessage(err: unknown, fallback: string): string {
    const http = err as HttpErrorResponse;
    if (http?.status === 0) return 'No se pudo conectar con el servidor.';
    const body = http?.error as { message?: string; details?: string[] } | null;
    const message = body?.message;
    if (message) {
      const details = body?.details?.length ? ` (${body.details.join('; ')})` : '';
      return message + details;
    }
    if (http?.status === 403) return 'No tienes permisos para realizar esta acción.';
    return fallback;
  }

  private toastError(summary: string, err: unknown): void {
    this.messageService.add({
      severity: 'error',
      summary,
      detail: this.backendMessage(err, 'Ocurrió un error inesperado.'),
      life: 6000,
    });
  }
}
