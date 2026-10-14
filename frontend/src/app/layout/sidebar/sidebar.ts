import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { getInitials } from '../../shared/utils/initials.helper';
import { LayoutService } from '../layout.service';

interface MenuItem {
  title: string;
  routerLink: string;
  permission?: string;
  administratorOnly?: boolean;
}

interface MenuSection {
  title: string;
  items: MenuItem[];
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './sidebar.html',
  styleUrl: './sidebar.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    class: 'shrink-0 select-none z-30 transition-all duration-300 ease-in-out',
    '[class.xl:w-64]': '!isCollapsed()',
    '[class.xl:w-\\[90px\\]]': 'isCollapsed()',
  },
})
export class Sidebar {
  protected readonly auth = inject(AuthService);
  protected readonly sidebarService = inject(LayoutService);
  private readonly router = inject(Router);

  readonly isCollapsed = computed(() => !this.sidebarService.isMobileOpen() && this.sidebarService.isCollapsed());
  readonly menuSections: MenuSection[] = [
    {
      title: 'GENERAL',
      items: [
        { title: 'Tablero', routerLink: '/dashboard' },
        { title: 'Notificaciones', routerLink: '/notificaciones', permission: 'NOTIFICACIONES_CONSULTAR' },
      ],
    },
    {
      title: 'ADMINISTRACIÓN',
      items: [
        { title: 'Usuarios', routerLink: '/users', administratorOnly: true },
        { title: 'Roles y permisos', routerLink: '/roles-permisos', administratorOnly: true },
        { title: 'Parámetros', routerLink: '/parametros', permission: 'PARAMETROS_SISTEMA_CONSULTAR' },
        { title: 'Calendario', routerLink: '/calendario-fabrica', permission: 'PARAMETROS_SISTEMA_CONSULTAR' },
      ],
    },
    {
      title: 'PRODUCTOS Y BOM',
      items: [
        { title: 'Artículos', routerLink: '/articulos', permission: 'ARTICULOS_CONSULTAR' },
        { title: 'Estructuras (BOM)', routerLink: '/bom', permission: 'BOM_CONSULTAR' },
      ],
    },
    {
      title: 'INVENTARIOS',
      items: [
        { title: 'Almacenes', routerLink: '/almacenes', permission: 'ALMACENES_CONSULTAR' },
        { title: 'Saldos, movimientos y Kardex', routerLink: '/inventario/saldos', permission: 'INVENTARIO_CONSULTAR' },
      ],
    },
  ];

  visibleSections(): MenuSection[] {
    return this.menuSections
      .map((section) => ({ ...section, items: section.items.filter((item) => this.canShow(item)) }))
      .filter((section) => section.items.length > 0);
  }

  getInitials = getInitials;

  toggleSidebar(): void {
    this.sidebarService.toggleSidebar();
  }

  onNavClick(event: MouseEvent): void {
    if ((event.target as HTMLElement).closest('a')) this.sidebarService.closeMobile();
  }

  logout(): void {
    this.sidebarService.closeMobile();
    this.auth.logout();
    void this.router.navigate(['/login']);
  }

  private canShow(item: MenuItem): boolean {
    if (item.administratorOnly) return this.auth.hasAnyRole(['ADMINISTRADOR']);
    return !item.permission || this.auth.hasPermission(item.permission);
  }
}
