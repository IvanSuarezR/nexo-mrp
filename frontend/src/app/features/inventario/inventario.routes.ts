import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const INVENTARIO_ROUTES: Routes = [
  {
    path: 'inventario/almacenes',
    loadChildren: () =>
      import('./almacenes/almacenes.routes').then((m) => m.ALMACENES_ROUTES),
  },
  {
    path: 'almacenes',
    redirectTo: 'inventario/almacenes',
    pathMatch: 'full',
  },
  {
    path: 'inventario/saldos',
    loadChildren: () =>
      import('./saldos/saldos.routes').then((m) => m.SALDOS_ROUTES),
  },
  {
    // HU-15: inventario físico y conciliación.
    path: 'inventario/fisico',
    canActivate: [permissionGuard],
    data: { permission: Permissions.INVENTARIO_CONSULTAR },
    loadComponent: () => import('./fisico/inventario-fisico').then((m) => m.InventarioFisicoPage),
  },
  {
    path: 'inventario',
    redirectTo: 'inventario/saldos',
    pathMatch: 'full',
  },
  {
    path: 'saldos',
    redirectTo: 'inventario/saldos',
    pathMatch: 'full',
  },
];
