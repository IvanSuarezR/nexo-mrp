import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';

export const ALMACENES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: 'ALMACENES_CONSULTAR' },
    loadComponent: () =>
      import('./pages/almacenes').then((m) => m.AlmacenesPage),
  },
];
