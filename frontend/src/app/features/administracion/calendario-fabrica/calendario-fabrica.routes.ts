import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';

export const CALENDARIO_FABRICA_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: 'PARAMETROS_SISTEMA_CONSULTAR' },
    loadComponent: () =>
      import('./pages/calendario-fabrica').then((m) => m.CalendarioFabrica),
  },
];
