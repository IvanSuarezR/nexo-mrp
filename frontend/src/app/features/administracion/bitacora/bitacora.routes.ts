import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const BITACORA_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    // El Admin audita su empresa; el Super Admin, la plataforma.
    data: { roles: ['ADMINISTRADOR', 'SUPER_ADMIN'] as AppRole[], title: 'Bitácora' },
    loadComponent: () => import('./pages/bitacora').then((m) => m.Bitacora),
  },
];
