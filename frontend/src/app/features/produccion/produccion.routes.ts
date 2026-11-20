import { Routes } from '@angular/router';
import { planModuleGuard } from '@core/guards/plan-module.guard';

/**
 * Dominio de Producción: pedidos de clientes, MPS, ATP y órdenes de producción (Sprint 3).
 * Mantiene alias de URL compatibles con los placeholders previos.
 */
export const PRODUCCION_ROUTES: Routes = [
  {
    path: 'produccion/pedidos-clientes',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'DEMANDA_PEDIDOS' },
    loadChildren: () =>
      import('./pedidos-clientes/pedidos-clientes.routes').then(
        (m) => m.PEDIDOS_CLIENTES_ROUTES,
      ),
  },
  {
    path: 'produccion/mps',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'MPS' },
    loadChildren: () => import('./mps/mps.routes').then((m) => m.MPS_ROUTES),
  },
  {
    path: 'produccion/ordenes',
    canActivate: [planModuleGuard],
    data: { requiredModule: 'PRODUCCION_BASICA' },
    loadChildren: () =>
      import('./ordenes-produccion/ordenes-produccion.routes').then((m) => m.ORDENES_PRODUCCION_ROUTES),
  },
  {
    path: 'mps',
    redirectTo: 'produccion/mps',
    pathMatch: 'full',
  },
  {
    path: 'atp',
    redirectTo: 'produccion/mps/atp',
    pathMatch: 'full',
  },
  {
    path: 'pedidos-clientes',
    redirectTo: 'produccion/pedidos-clientes',
    pathMatch: 'full',
  },
  {
    path: 'produccion',
    redirectTo: 'produccion/pedidos-clientes',
    pathMatch: 'full',
  },
];
