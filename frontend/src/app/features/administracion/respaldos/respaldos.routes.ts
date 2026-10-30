import { Routes } from '@angular/router';
import { planModuleGuard } from '@core/guards/plan-module.guard';
import { roleGuard } from '@core/guards/role.guard';
import { AppRole } from '@core/permissions/role.model';

export const RESPALDOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [roleGuard, planModuleGuard],
    data: { roles: ['ADMINISTRADOR'] as AppRole[], requiredModule: 'RESPALDOS', title: 'Respaldos' },
    loadComponent: () => import('./pages/respaldos').then((m) => m.Respaldos),
  },
];
