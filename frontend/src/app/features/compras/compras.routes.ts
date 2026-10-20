import { Routes } from '@angular/router';

/** Dominio de Compras: agrega sus subfeatures y mantiene alias de URL compatibles. */
export const COMPRAS_ROUTES: Routes = [
  {
    path: 'compras/proveedores',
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
