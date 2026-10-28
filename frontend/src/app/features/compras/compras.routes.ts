import { Routes } from '@angular/router';
import { planModuleGuard } from '@core/guards/plan-module.guard';

/** Dominio de Compras: agrega sus subfeatures y mantiene alias de URL compatibles. */
export const COMPRAS_ROUTES: Routes = [
  {
    path: 'compras/recepciones',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'PROVEEDORES' },
    loadChildren: () =>
      import('./ordenes/recepciones.routes').then((m) => m.RECEPCIONES_ROUTES),
  },
  {
    path: 'compras/proveedores',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'PROVEEDORES' },
    loadChildren: () =>
      import('./proveedores/proveedores.routes').then((m) => m.PROVEEDORES_ROUTES),
  },
  {
    path: 'proveedores',
    redirectTo: 'compras/proveedores',
    pathMatch: 'full',
  },
  {
    path: 'compras',
    redirectTo: 'compras/proveedores',
    pathMatch: 'full',
  },
];
