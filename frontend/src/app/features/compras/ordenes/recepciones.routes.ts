import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const RECEPCIONES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PROVEEDORES_CONSULTAR },
    loadComponent: () => import('./pages/recepciones').then((m) => m.RecepcionesPage),
  },
];
