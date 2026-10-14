import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';

export const ARTICULOS_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: 'ARTICULOS_CONSULTAR' },
    loadComponent: () =>
      import('./pages/articulos').then((m) => m.ArticulosPage),
  },
];
