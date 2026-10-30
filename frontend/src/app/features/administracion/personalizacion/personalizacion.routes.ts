import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

/** El Admin y los roles propios con el permiso de personalizar la empresa. */
export const PERSONALIZACION_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PERSONALIZACION_EDITAR },
    loadComponent: () =>
      import('./pages/personalizacion').then((module) => module.Personalizacion),
  },
];
