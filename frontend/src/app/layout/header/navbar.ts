import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { LayoutService } from '../layout.service';

import { getInitials } from '../../shared/utils/initials.helper';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [RouterLink],
  templateUrl: './navbar.html',
  styleUrl: './navbar.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Navbar {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarService = inject(LayoutService);
  private readonly router = inject(Router);

  /** Leemos el estado reactivo currentUser directamente de AuthService */
  readonly currentUser = this.auth.currentUser;

  /** Estado del dropdown de perfil en escritorio */
  readonly isProfileMenuOpen = signal<boolean>(false);

  /** Estado del menú desplegable de opciones en móvil/tablet (< xl) */
  readonly isMobileMenuOpen = signal<boolean>(false);

  /** Helper para iniciales de avatar circular (ej. 'Administrador Sistema' -> 'AS') */
  readonly getInitials = getInitials;

  protected onHamburgerClick(): void {
    if (typeof window !== 'undefined' && window.innerWidth < 1280) {
      this.sidebarService.openMobile();
    } else {
      this.sidebarService.toggleSidebar();
    }
  }

  protected toggleProfileMenu(): void {
    this.isProfileMenuOpen.update((open) => !open);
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

  protected logout(): void {
    this.closeProfileMenu();
    this.closeMobileMenu();
    this.auth.logout();
    void this.router.navigateByUrl('/login');
  }
}
