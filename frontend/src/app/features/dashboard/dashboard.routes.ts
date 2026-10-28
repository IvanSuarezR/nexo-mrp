import { Routes } from '@angular/router';

/**
 * Lo abre cualquier usuario de empresa, también con roles propios; cada tarjeta se muestra según
 * sus permisos. Al Super Admin lo devuelve a su consola el nivelGuard del layout.
 */
export const DASHBOARD_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./pages/dashboard').then((m) => m.Dashboard),
  },
];
