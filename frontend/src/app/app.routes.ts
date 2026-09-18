import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';
import { roleGuard } from './core/auth/role.guard';
import { AppRole } from './core/role.model';

const ALL_ROLES: AppRole[] = [
  'ADMINISTRADOR',
  'PLANIFICADOR',
  'COMPRADOR',
  'ALMACENERO',
  'JEFE_PRODUCCION',
  'OPERADOR_DE_PLANTA',
];

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () => import('./auth/login/login').then((m) => m.Login),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/main-layout/main-layout').then((m) => m.MainLayout),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },

      // 1. Inicio
      {
        path: 'dashboard',
        canActivate: [roleGuard],
        data: { roles: ALL_ROLES },
        loadComponent: () => import('./features/dashboard/dashboard').then((m) => m.Dashboard),
      },

      // 2. Módulo ADMINISTRADOR
      {
        path: 'users',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[] },
        loadComponent: () => import('./features/usuarios/users').then((m) => m.Users),
      },
      {
        path: 'roles-permisos',
        canActivate: [roleGuard],
        data: {
          roles: ['ADMINISTRADOR'] as AppRole[],
          title: 'Roles y Permisos',
          description: 'Definición de roles, perfiles y políticas de acceso.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'auditoria',
        canActivate: [roleGuard],
        data: {
          roles: ['ADMINISTRADOR'] as AppRole[],
          title: 'Auditoría del Sistema',
          description: 'Registro de trazabilidad, eventos y logs de seguridad.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'parametros',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[] },
        loadComponent: () => import('./features/parametros/parametros').then((m) => m.Parametros),
      },

      // 3. Módulo PLANIFICADOR
      {
        path: 'articulos',
        canActivate: [roleGuard],
        data: { roles: ['PLANIFICADOR'] as AppRole[] },
        loadComponent: () => import('./features/articulos/articulos').then((m) => m.Articulos),
      },
      {
        path: 'bom',
        canActivate: [roleGuard],
        data: { roles: ['PLANIFICADOR'] as AppRole[] },
        loadComponent: () => import('./features/bom/bom').then((m) => m.Bom),
      },
      {
        path: 'mps',
        canActivate: [roleGuard],
        data: {
          roles: ['PLANIFICADOR', 'JEFE_PRODUCCION'] as AppRole[],
          title: 'MPS (Plan Maestro de Producción)',
          description: 'Programación maestra de productos terminados.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'planificacion',
        canActivate: [roleGuard],
        data: { roles: ['PLANIFICADOR'] as AppRole[] },
        loadComponent: () =>
          import('./features/planificacion/planificacion').then((m) => m.Planificacion),
      },

      // 4. Módulo COMPRADOR
      {
        path: 'proveedores',
        canActivate: [roleGuard],
        data: {
          roles: ['COMPRADOR'] as AppRole[],
          title: 'Proveedores',
          description: 'Gestión de proveedores, cotizaciones y condiciones de compra.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },

      // 5. Módulo ALMACENERO
      {
        path: 'almacenes',
        canActivate: [roleGuard],
        data: { roles: ['ALMACENERO'] as AppRole[] },
        loadComponent: () =>
          import('./features/inventarios/almacenes/almacenes').then((m) => m.Almacenes),
      },
      {
        path: 'ubicaciones',
        canActivate: [roleGuard],
        data: { roles: ['ALMACENERO'] as AppRole[] },
        loadComponent: () =>
          import('./features/inventarios/ubicaciones/ubicaciones').then((m) => m.Ubicaciones),
      },
      {
        path: 'inventario',
        canActivate: [roleGuard],
        data: { roles: ['ALMACENERO'] as AppRole[] },
        loadComponent: () =>
          import('./features/inventarios/saldos/saldos').then((m) => m.Saldos),
      },
      {
        path: 'saldos',
        redirectTo: 'inventario',
        pathMatch: 'full',
      },
      {
        path: 'movimientos',
        canActivate: [roleGuard],
        data: { roles: ['ALMACENERO'] as AppRole[] },
        loadComponent: () =>
          import('./features/inventarios/movimientos/movimientos').then((m) => m.Movimientos),
      },
      {
        path: 'almacen/movimientos',
        redirectTo: 'movimientos',
        pathMatch: 'full',
      },
      {
        path: 'kardex',
        canActivate: [roleGuard],
        data: { roles: ['ALMACENERO'] as AppRole[] },
        loadComponent: () => import('./features/inventarios/kardex/kardex').then((m) => m.Kardex),
      },

      // 6. Módulo JEFE_PRODUCCION
      {
        path: 'pedidos-clientes',
        canActivate: [roleGuard],
        data: {
          roles: ['JEFE_PRODUCCION'] as AppRole[],
          title: 'Pedidos de Clientes',
          description: 'Revisión de pedidos comerciales comprometidos.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },

      // 7. Módulo OPERADOR_DE_PLANTA
      {
        path: 'registrar-consumo',
        canActivate: [roleGuard],
        data: {
          roles: ['OPERADOR_DE_PLANTA'] as AppRole[],
          title: 'Registrar Consumo',
          description: 'Reporte de materiales utilizados y unidades producidas por turno.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },

      // 8. Reportes
      {
        path: 'reportes',
        canActivate: [roleGuard],
        data: {
          roles: [
            'ADMINISTRADOR',
            'PLANIFICADOR',
            'COMPRADOR',
            'JEFE_PRODUCCION',
          ] as AppRole[],
          title: 'Reportes y Analítica',
          description: 'Métricas clave, eficiencia de planta e informes de rendimiento.',
        },
        loadComponent: () =>
          import('./features/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      {
        path: 'inventory',
        loadComponent: () => import('./pages/inventory/inventory').then((m) => m.Inventory),
      },
      {
        path: 'planning',
        loadComponent: () => import('./pages/inventory/inventory-planning').then((m) => m.InventoryPlanning),
      },
      {
        path: 'articles',
        loadComponent: () => import('./pages/articles/articles').then((m) => m.Articles),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];


