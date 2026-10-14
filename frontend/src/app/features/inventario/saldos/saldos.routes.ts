import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const SALDOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.INVENTARIO_CONSULTAR },
    loadComponent: () =>
      import('./pages/saldos-inventario').then((m) => m.SaldosInventarioPage),
  },
];
