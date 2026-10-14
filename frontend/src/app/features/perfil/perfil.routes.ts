import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { ALL_ROLES } from '@core/permissions/role.model';

export const PERFIL_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ALL_ROLES },
    loadComponent: () =>
      import('./pages/profile').then((m) => m.ProfileComponent),
  },
];
