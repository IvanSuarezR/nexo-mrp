import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const USERS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[] },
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

export const USUARIOS_ROUTES: Routes = [
  {
    path: 'users',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[] },
    loadComponent: () => import('./pages/users').then((m) => m.Users),
  },
  {
    path: 'roles-permisos',
    canActivate: [roleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[] },
    loadComponent: () =>
      import('./pages/roles-permisos').then((m) => m.RolesPermisos),
  },
];
