import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const CALENDARIO_FABRICA_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PARAMETROS_SISTEMA_CONSULTAR },
    loadComponent: () =>
      import('./pages/calendario-fabrica').then((m) => m.CalendarioFabrica),
  },
];
