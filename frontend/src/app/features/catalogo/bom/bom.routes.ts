import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const BOM_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.BOM_CONSULTAR },
    loadComponent: () => import('./pages/bom').then((m) => m.Bom),
  },
];
