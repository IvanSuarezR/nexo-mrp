import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MessageService } from 'primeng/api';
import { AuthService } from '@core/auth/auth.service';
import { rolLabel } from '@core/permissions/role.model';
import { getInitials } from '@shared/utils/initials.helper';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [FormsModule, DatePipe],
  templateUrl: './profile.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileComponent {
  protected readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);

  readonly user = this.auth.currentUser;
  readonly editing = signal(false);
  readonly saving = signal(false);
  readonly initials = computed(() => getInitials(this.user()?.fullName));
  readonly primaryRole = computed(() => this.user()?.roles?.[0] ?? 'USUARIO');
  readonly rolesFormatted = computed(
    () => this.user()?.roles?.map(rolLabel).join(', ') || 'Sin roles asignados',
  );
  readonly rolLabel = rolLabel;

  nombre = '';
  apellido = '';
  telefono = '';
  password = '';
  passwordConfirmation = '';

  editar(): void {
    const user = this.user();
    if (!user) return;
    this.nombre = user.nombre ?? user.fullName.split(' ')[0] ?? '';
    this.apellido = user.apellido ?? user.fullName.split(' ').slice(1).join(' ');
    this.telefono = user.telefono ?? '';
    this.password = '';
    this.passwordConfirmation = '';
    this.editing.set(true);
  }

  cancelar(): void {
    this.editing.set(false);
    this.password = '';
    this.passwordConfirmation = '';
  }

  guardar(): void {
    if (this.saving()) return;
    if (!this.nombre.trim() || !this.apellido.trim()) {
      this.warn('Nombre y apellido son obligatorios.');
      return;
    }
    if (this.password || this.passwordConfirmation) {
      if (this.password.length < 8) {
        this.warn('La contraseña debe tener al menos 8 caracteres.');
        return;
      }
      if (this.password !== this.passwordConfirmation) {
        this.warn('La contraseña y su confirmación no coinciden.');
        return;
      }
    }

    this.saving.set(true);
    this.auth.updateProfile({
      nombre: this.nombre.trim(),
      apellido: this.apellido.trim(),
      telefono: this.telefono.trim() || undefined,
      ...(this.password ? { password: this.password, passwordConfirmation: this.passwordConfirmation } : {}),
    }).subscribe({
      next: () => {
        this.saving.set(false);
        this.editing.set(false);
        this.password = '';
        this.passwordConfirmation = '';
        this.messageService.add({ severity: 'success', summary: 'Perfil actualizado', detail: 'Tus datos se guardaron correctamente.' });
      },
      error: (err: HttpErrorResponse) => {
        this.saving.set(false);
        this.messageService.add({
          severity: 'error',
          summary: 'No se pudo actualizar el perfil',
          detail: err.error?.message ?? 'Ocurrió un error al guardar tus datos.',
          life: 6000,
        });
      },
    });
  }

  private warn(detail: string): void {
    this.messageService.add({ severity: 'warn', summary: 'Revisa el formulario', detail });
  }
}
