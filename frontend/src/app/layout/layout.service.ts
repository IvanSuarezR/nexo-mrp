import { Injectable, signal } from '@angular/core';

@Injectable({
  providedIn: 'root',
})
export class LayoutService {
  /** Estado de colapso en pantallas de escritorio (xl:) */
  readonly isCollapsed = signal<boolean>(false);

  /** Estado del drawer en pantallas móviles/tablets (< xl) */
  readonly isMobileOpen = signal<boolean>(false);

  openMobile(): void {
    this.isMobileOpen.set(true);
  }

  closeMobile(): void {
    this.isMobileOpen.set(false);
  }

  toggleMobile(): void {
    this.isMobileOpen.update((open) => !open);
  }

  toggleSidebar(): void {
    if (typeof window !== 'undefined' && window.innerWidth < 1280) {
      this.toggleMobile();
    } else {
      this.isCollapsed.update((collapsed) => !collapsed);
    }
  }

  setCollapsed(collapsed: boolean): void {
    this.isCollapsed.set(collapsed);
  }

  collapse(): void {
    this.isCollapsed.set(true);
  }

  expand(): void {
    this.isCollapsed.set(false);
  }
}
