import { Routes } from '@angular/router';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const BOM_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard],
    data: { roles: ['PLANIFICADOR'] as AppRole[] },
    loadComponent: () => import('./pages/bom').then((m) => m.Bom),
  },
];
