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
    path: 'mrp/ordenes-planificadas',
    loadChildren: () =>
      import('./ordenes-planificadas/ordenes-planificadas.routes').then(
        (m) => m.ORDENES_PLANIFICADAS_ROUTES,
      ),
  },
  {
    path: 'mrp/excepciones',
    loadChildren: () =>
      import('./excepciones/excepciones.routes').then((m) => m.EXCEPCIONES_ROUTES),
  },
  {
    path: 'mrp/pegging',
    loadChildren: () => import('./pegging/pegging.routes').then((m) => m.PEGGING_ROUTES),
  },
];
