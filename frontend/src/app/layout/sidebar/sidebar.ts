import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { HasRoleDirective } from '../../shared/directives/has-role.directive';
import { LayoutService } from '../layout.service';
import { getInitials } from '../../shared/utils/initials.helper';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, HasRoleDirective],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'shrink-0 select-none z-30 transition-all duration-300 ease-in-out',
    '[class.xl:w-64]': '!isCollapsed()',
    '[class.xl:w-\[90px\]]': 'isCollapsed()',
  },
})
export class Sidebar {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarService = inject(LayoutService);
  private readonly router = inject(Router);

  /** Helper para iniciales de avatar circular (ej. 'Administrador Sistema' -> 'AS') */
  readonly getInitials = getInitials;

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
