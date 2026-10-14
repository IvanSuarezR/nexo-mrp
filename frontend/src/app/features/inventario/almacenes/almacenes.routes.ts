import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const ALMACENES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.ALMACENES_CONSULTAR },
    loadComponent: () =>
      import('./pages/almacenes').then((m) => m.AlmacenesPage),
  },
];
