import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

/** El botón "Ejecutar MRP" se gatea aparte con `MRP_EJECUTAR` en la propia página. */
export const EJECUCION_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.MRP_CONSULTAR },
    loadComponent: () =>
      import('./pages/ejecucion-mrp').then((m) => m.EjecucionMrpPage),
  },
];
