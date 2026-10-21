import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const POLITICAS_LOTE_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MRP_CONSULTAR },
    loadComponent: () =>
      import('./pages/politicas-lote').then((m) => m.PoliticasLotePage),
  },
];
