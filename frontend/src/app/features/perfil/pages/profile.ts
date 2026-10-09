import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { AuthService } from '../../../core/auth/auth.service';
import { getInitials } from '../../../shared/utils/initials.helper';

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [],
  templateUrl: './profile.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileComponent {
  protected readonly auth = inject(AuthService);

  /** Leemos el estado global reactivo de currentUser sin disparar peticiones HTTP extra */
  readonly user = this.auth.currentUser;

  /** Iniciales calculadas reactivamente a partir del nombre completo */
  readonly initials = computed(() => {
    return getInitials(this.user()?.fullName);
  });

  /** Rol principal */
  readonly primaryRole = computed(() => {
    const roles = this.user()?.roles;
    return roles && roles.length > 0 ? roles[0] : 'USUARIO';
  });

  /** Lista de roles formateada */
  readonly rolesFormatted = computed(() => {
    const roles = this.user()?.roles;
    if (!roles || roles.length === 0) return 'Sin roles asignados';
    return roles.join(', ');
  });
}
