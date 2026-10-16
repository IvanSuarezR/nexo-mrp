import { Routes } from '@angular/router';
import { authGuard } from '@core/guards/auth.guard';
import { permissionGuard } from '@core/guards/permission.guard';
import { roleGuard } from '@core/guards/role.guard';
import { Permissions } from '@core/permissions/permission.constants';
import { AppRole } from '@core/permissions/role.model';

export const routes: Routes = [
  {
    path: 'login',
    loadChildren: () => import('./features/auth/auth.routes').then((m) => m.AUTH_ROUTES),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/main-layout/main-layout').then((m) => m.MainLayout),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },

      // 1. Dashboard y Perfil
      {
        path: 'dashboard',
        loadChildren: () =>
          import('./features/dashboard/dashboard.routes').then((m) => m.DASHBOARD_ROUTES),
      },
      {
        path: 'perfil',
        loadChildren: () => import('./features/perfil/perfil.routes').then((m) => m.PERFIL_ROUTES),
      },
      {
        path: 'notificaciones',
        canActivate: [permissionGuard],
        data: { permission: Permissions.NOTIFICACIONES_CONSULTAR },
        loadComponent: () =>
          import('./features/notificaciones/pages/notificaciones').then((m) => m.NotificacionesPage),
      },
      {
        path: 'profile',
        redirectTo: 'perfil',
        pathMatch: 'full',
      },

      // 2. Dominios de Negocio (Fase 5)
      {
        path: '',
        loadChildren: () =>
          import('./features/administracion/administracion.routes').then(
            (m) => m.ADMINISTRACION_ROUTES,
          ),
      },
      {
        path: '',
        loadChildren: () =>
          import('./features/catalogo/catalogo.routes').then((m) => m.CATALOGO_ROUTES),
      },
      {
        path: '',
        loadChildren: () =>
          import('./features/inventario/inventario.routes').then((m) => m.INVENTARIO_ROUTES),
      },
      {
        path: '',
        loadChildren: () =>
          import('./features/mrp/mrp.routes').then((m) => m.MRP_ROUTES),
      },

      // 3. Placeholders para futuros dominios (Fase 7: Compras, Producción, Reportes)
      {
        path: 'mps',
        canActivate: [roleGuard],
        data: {
          roles: ['PLANIFICADOR', 'JEFE_PRODUCCION'] as AppRole[],
          title: 'MPS (Plan Maestro de Producción)',
          description: 'Programación maestra de productos terminados.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'proveedores',
        canActivate: [roleGuard],
        data: {
          roles: ['COMPRADOR'] as AppRole[],
          title: 'Proveedores',
          description: 'Gestión de proveedores, cotizaciones y condiciones de compra.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'solicitudes-compra',
        canActivate: [roleGuard],
        data: {
          roles: ['COMPRADOR'] as AppRole[],
          title: 'Solicitudes de Compra',
          description: 'Requerimientos generados por inventarios y necesidades MRP.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'ordenes-compra',
        canActivate: [roleGuard],
        data: {
          roles: ['COMPRADOR'] as AppRole[],
          title: 'Órdenes de Compra',
          description: 'Emisión, seguimiento y recepción de pedidos de compra.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'pedidos-clientes',
        canActivate: [roleGuard],
        data: {
          roles: ['JEFE_PRODUCCION'] as AppRole[],
          title: 'Pedidos de Clientes',
          description: 'Revisión de pedidos comerciales comprometidos.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'atp',
        canActivate: [roleGuard],
        data: {
          roles: ['JEFE_PRODUCCION'] as AppRole[],
          title: 'ATP (Capacidad de Promesa)',
          description: 'Disponibilidad real para prometer entregas a clientes.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'ordenes-produccion',
        canActivate: [roleGuard],
        data: {
          roles: ['JEFE_PRODUCCION', 'OPERADOR_DE_PLANTA'] as AppRole[],
          title: 'Órdenes de Producción',
          description: 'Control de órdenes, asignación de líneas y seguimiento de avance.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'registrar-consumo',
        canActivate: [roleGuard],
        data: {
          roles: ['OPERADOR_DE_PLANTA'] as AppRole[],
          title: 'Registrar Consumo',
          description: 'Reporte de materiales utilizados y unidades producidas por turno.',
        },
        loadComponent: () =>
          import('@shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'reportes',
        canActivate: [roleGuard],
        data: {
          roles: ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'] as AppRole[],
          title: 'Reportes y Analítica',
          description: 'Métricas clave, eficiencia de planta e informes de rendimiento.',
        },
        loadComponent: () =>
          import('./features/reportes/pages/informes.component').then((m) => m.InformesComponent),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
