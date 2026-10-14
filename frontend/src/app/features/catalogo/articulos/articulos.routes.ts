import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const ARTICULOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.ARTICULOS_CONSULTAR },
    loadComponent: () =>
      import('./pages/articulos').then((m) => m.ArticulosPage),
  },
];
