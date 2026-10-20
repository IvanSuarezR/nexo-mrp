import { Routes } from '@angular/router';

export const MRP_ROUTES: Routes = [
  {
    path: 'mrp',
    pathMatch: 'full',
    redirectTo: 'mrp/ejecucion',
  },
  {
    path: 'mrp/ejecucion',
    loadChildren: () =>
      import('./ejecucion/ejecucion.routes').then((m) => m.EJECUCION_ROUTES),
  },
  {
    path: 'mrp/politicas-lote',
    loadChildren: () =>
      import('./politicas-lote/politicas-lote.routes').then((m) => m.POLITICAS_LOTE_ROUTES),
  },
  {
    // HU-21: las órdenes planificadas se ven en el detalle de la corrida (/mrp/ejecucion).
    path: 'mrp/ordenes-planificadas',
    pathMatch: 'full',
    redirectTo: 'mrp/ejecucion',
  },
  {
    // HU-22: las excepciones se ven en el detalle de la corrida (/mrp/ejecucion).
    path: 'mrp/excepciones',
    pathMatch: 'full',
    redirectTo: 'mrp/ejecucion',
  },
  {
    path: 'mrp/pegging',
    loadChildren: () => import('./pegging/pegging.routes').then((m) => m.PEGGING_ROUTES),
  },
];
