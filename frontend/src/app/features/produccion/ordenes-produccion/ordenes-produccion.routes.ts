import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const ORDENES_PRODUCCION_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PRODUCCION_CONSULTAR },
    loadComponent: () => import('./pages/ordenes-produccion').then((m) => m.OrdenesProduccionPage),
  },
];
