import { Routes } from '@angular/router';
import { permissionGuard } from '@core/guards/permission.guard';
import { Permissions } from '@core/permissions/permission.constants';

export const PEDIDOS_CLIENTES_ROUTES: Routes = [
  {
    path: '',
    canActivate: [permissionGuard],
    data: { permission: Permissions.PEDIDOS_CONSULTAR },
    loadComponent: () =>
      import('./pages/pedidos-clientes').then((m) => m.PedidosClientesPage),
  },
];
