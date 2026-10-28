import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

/**
 * Plan Maestro de Producción y su pestaña de ATP.
 *
 * Ambas rutas cargan `MpsPage`; `data.tab` indica la pestaña inicial, de modo que
 * `/produccion/mps/atp` abre directamente la vista ATP sin duplicar navegación.
 */
export const MPS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MPS_CONSULTAR, tab: 'mps' },
    loadComponent: () => import('./pages/mps').then((m) => m.MpsPage),
  },
  {
    path: 'atp',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MPS_CONSULTAR, tab: 'atp' },
    loadComponent: () => import('./pages/mps').then((m) => m.MpsPage),
  },
];
