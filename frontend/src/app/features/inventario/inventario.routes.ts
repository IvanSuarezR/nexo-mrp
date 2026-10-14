import { Routes } from '@angular/router';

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
