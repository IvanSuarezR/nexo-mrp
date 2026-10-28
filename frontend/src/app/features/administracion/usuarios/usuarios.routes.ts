import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const USERS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    // El Admin gestiona los usuarios de su empresa; el Super Admin, las cuentas de plataforma.
    data: { roles: ['ADMINISTRADOR', 'SUPER_ADMIN'] as AppRole[] },
    loadComponent: () => import('./pages/users').then((m) => m.Users),
  },
];

export const ROLES_PERMISOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[] },
    loadComponent: () =>
      import('./pages/roles-permisos').then((m) => m.RolesPermisos),
  },
];

