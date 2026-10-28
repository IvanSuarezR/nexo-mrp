import { Routes } from '@angular/router';
import { planModuleGuard } from '@core/guards/plan-module.guard';

export const SOLICITUDES_MATERIALES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'INVENTARIOS' },
    loadComponent: () =>
      import('./pages/solicitudes-materiales').then((m) => m.SolicitudesMaterialesPage),
  },
];
