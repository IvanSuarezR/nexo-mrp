import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const PROVEEDORES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PROVEEDORES_CONSULTAR },
    loadComponent: () => import('./pages/proveedores').then((m) => m.ProveedoresPage),
  },
];
