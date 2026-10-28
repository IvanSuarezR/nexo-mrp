import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const PERSONALIZACION_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[] },
    loadComponent: () =>
      import('./pages/personalizacion').then((module) => module.Personalizacion),
  },
];