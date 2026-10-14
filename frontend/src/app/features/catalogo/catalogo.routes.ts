import { Routes } from '@angular/router';

export const CATALOGO_ROUTES: Routes = [
  {
    path: 'articulos',
    loadChildren: () =>
      import('./articulos/articulos.routes').then((m) => m.ARTICULOS_ROUTES),
  },
  {
    path: 'bom',
    loadChildren: () =>
      import('./bom/bom.routes').then((m) => m.BOM_ROUTES),
  },
];
