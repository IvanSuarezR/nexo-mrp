import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const MPS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MPS_CONSULTAR },
    loadComponent: () => import('./pages/mps').then((m) => m.MpsPage),
  },
];
