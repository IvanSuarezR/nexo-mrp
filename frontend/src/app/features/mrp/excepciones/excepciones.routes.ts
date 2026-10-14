import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

// TODO: Cambiar a permissionGuard cuando existan los permisos MRP_* en backend
export const EXCEPCIONES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR', 'PLANIFICADOR'] as AppRole[] },
    loadComponent: () =>
      import('./pages/excepciones').then((m) => m.ExcepcionesPage),
  },
];
