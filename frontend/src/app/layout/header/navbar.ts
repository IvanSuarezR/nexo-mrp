import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '@core/auth/auth.service';
import { rolLabel } from '@core/permissions/role.model';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { LayoutService } from '../layout.service';

import { getInitials } from '@shared/utils/initials.helper';
import { NotificacionesStore } from '../../features/notificaciones/services/notificaciones.store';
import { AsistenteAyudaService } from '@core/ayuda/asistente-ayuda.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink, DatePipe, TranslatePipe],
  templateUrl: './navbar.html',
  styleUrl: './navbar.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Navbar implements OnInit, OnDestroy {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarService = inject(LayoutService);
  protected readonly theme = inject(TenantThemeService);
  protected readonly asistente = inject(AsistenteAyudaService);
  protected readonly rolLabel = rolLabel;

  protected readonly nivelLabel = computed(() => {
    switch (this.auth.nivel()) {
      case 'SUPER_ADMIN':
        return 'Super Admin';
      case 'ADMIN':
        return 'Admin de empresa';
      default:
        return 'Usuario';
    }
  });
  private readonly router = inject(Router);
  readonly notificacionesStore = inject(NotificacionesStore);
  private pollingId: ReturnType<typeof setInterval> | null = null;

  /** Leemos el estado reactivo currentUser directamente de AuthService */
  readonly currentUser = this.auth.currentUser;

  /** Estado del dropdown de perfil en escritorio */
  readonly isProfileMenuOpen = signal<boolean>(false);

  /** Estado del menú desplegable de opciones en móvil/tablet (< xl) */
  readonly isMobileMenuOpen = signal<boolean>(false);

  readonly isNotificationsOpen = signal<boolean>(false);

  /** Helper para iniciales de avatar circular (ej. 'Administrador Sistema' -> 'AS') */
  readonly getInitials = getInitials;

  ngOnInit(): void {
    if (!this.auth.hasPermission('NOTIFICACIONES_CONSULTAR')) return;
    this.notificacionesStore.cargarResumen();
    this.pollingId = setInterval(() => this.notificacionesStore.cargarResumen(), 60_000);
  }

  ngOnDestroy(): void {
    if (this.pollingId) clearInterval(this.pollingId);
  }

  protected toggleNotifications(): void {
    this.isNotificationsOpen.update((open) => !open);
    this.isProfileMenuOpen.set(false);
    if (this.isNotificationsOpen()) this.notificacionesStore.cargarRecientes();
  }

  protected closeNotifications(): void {
    this.isNotificationsOpen.set(false);
  }

  protected onHamburgerClick(): void {
    if (typeof window !== 'undefined' && window.innerWidth < 1280) {
      this.sidebarService.openMobile();
    } else {
      this.sidebarService.toggleSidebar();
    }
  }

  protected toggleProfileMenu(): void {
    this.isProfileMenuOpen.update((open) => !open);
    this.isNotificationsOpen.set(false);
  }

  protected closeProfileMenu(): void {
    this.isProfileMenuOpen.set(false);
  }

  protected toggleMobileMenu(): void {
    this.isMobileMenuOpen.update((open) => !open);
  }

  protected closeMobileMenu(): void {
    this.isMobileMenuOpen.set(false);
  }

  /** Cambia entre claro y oscuro al instante y lo guarda en la cuenta de la persona. */
  protected alternarModo(): void {
    const tema = this.theme.modoEfectivo() === 'OSCURO' ? 'CLARO' : 'OSCURO';
    this.theme.establecerTema(tema);
    this.auth.guardarTema(tema).subscribe({ error: () => undefined });
  }

  protected logout(): void {
    this.closeProfileMenu();
    this.closeMobileMenu();
    this.auth.logout();
    void this.router.navigateByUrl('/login');
  }
}
