import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';

export const SALDOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: 'INVENTARIO_CONSULTAR' },
    loadComponent: () =>
      import('./pages/saldos-inventario').then((m) => m.SaldosInventarioPage),
  },
];
