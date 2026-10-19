import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const ORDENES_PLANIFICADAS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MRP_CONSULTAR },
    loadComponent: () =>
      import('./pages/ordenes-planificadas').then((m) => m.OrdenesPlanificadasPage),
  },
];
