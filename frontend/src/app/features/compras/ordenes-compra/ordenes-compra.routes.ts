import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const ORDENES_COMPRA_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.COMPRAS_CONSULTAR },
    loadComponent: () => import('./pages/ordenes-compra').then((m) => m.OrdenesCompraPage),
  },
];
