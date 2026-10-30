import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthService } from '@core/auth/auth.service';
import { rolLabel } from '@core/permissions/role.model';
import { LayoutService } from '../layout.service';
import { getInitials } from '@shared/utils/initials.helper';
import { SIDEBAR_MENU, isNavItemVisible } from './sidebar-menu.config';
import { TenantThemeService } from '@core/theme/tenant-theme.service';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, TranslatePipe],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'shrink-0 select-none z-30 transition-all duration-300 ease-in-out',
    '[class.xl:w-64]': '!isCollapsed()',
    '[class.xl:w-[90px]]': 'isCollapsed()',
  },
})
export class Sidebar {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarService = inject(LayoutService);
  protected readonly theme = inject(TenantThemeService);
  private readonly router = inject(Router);

  /** Helper para iniciales de avatar circular (ej. 'Administrador Sistema' -> 'AS') */
  readonly getInitials = getInitials;

  /** Roles del usuario con nombres legibles ("Jefe de producción", no "JEFE_PRODUCCION"). */
  readonly rolesLegibles = computed(() => {
    const user = this.auth.currentUser();
    const roles = user?.roles?.length ? user.roles : user?.role ? [user.role] : [];
    return roles.map(rolLabel).join(', ');
  });

  /**
   * Vista de botones colapsados (solo iconos):
   * Únicamente en desktop cuando isCollapsed sea true. En móvil, el drawer siempre se muestra expandido con textos completos.
   */
  readonly isCollapsed = computed(() => {
    if (this.sidebarService.isMobileOpen()) {
      return false;
    }
    return this.sidebarService.isCollapsed();
  });

  /**
   * Menú reactivo filtrado según los roles y permisos actuales del usuario.
   * Regla FASE 5d: Un ítem con 'permission' lo valida con auth.hasPermission; si tiene 'roles', con rol.
   * Un grupo es visible si al menos uno de sus ítems es visible.
   */
  readonly menu = computed(() => {
    const roles = this.auth.userRoles();
    const preferences = this.theme.config().itemsMenu;
    // Suscripción reactiva explícita a la señal de permisos y módulos del plan
    this.auth.userPermissions();
    this.auth.userModules();
    return SIDEBAR_MENU.map((group) => ({
      ...group,
      visibleItems: group.items
        .filter((item) =>
          isNavItemVisible(
            item,
            roles,
            (perm) => this.auth.hasPermission(perm),
            (mod) => this.auth.hasModule(mod)
          )
        )
        .filter((item) => preferences[item.route]?.visible !== false)
        .sort((left, right) =>
          (preferences[left.route]?.orden ?? Number.MAX_SAFE_INTEGER)
          - (preferences[right.route]?.orden ?? Number.MAX_SAFE_INTEGER),
        ),
    })).filter((group) => group.visibleItems.length > 0);
  });

  toggleSidebar(): void {
    this.sidebarService.toggleSidebar();
  }

  onNavClick(event: MouseEvent): void {
    const target = event.target as HTMLElement;
    if (target.closest('a')) {
      this.sidebarService.closeMobile();
    }
  }

  protected logout(): void {
    this.sidebarService.closeMobile();
    this.auth.logout();
    void this.router.navigate(['/login']);
  }
}
