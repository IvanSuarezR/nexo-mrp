import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { roleGuard } from './core/guards/role.guard';
import { permissionGuard } from './core/guards/permission.guard';
import { AppRole } from './core/permissions/role.model';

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
    loadComponent: () => import('./features/auth/pages/login').then((m) => m.Login),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/main-layout/main-layout').then((m) => m.MainLayout),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'dashboard' },

      // 1. Inicio y Perfil de Usuario
      {
        path: 'dashboard',
        canActivate: [roleGuard],
        data: { roles: ALL_ROLES },
        loadComponent: () =>
          import('./features/dashboard/pages/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'perfil',
        canActivate: [roleGuard],
        data: { roles: ALL_ROLES },
        loadComponent: () =>
          import('./features/perfil/pages/profile').then((m) => m.ProfileComponent),
      },
      {
        path: 'profile',
        redirectTo: 'perfil',
        pathMatch: 'full',
      },

      // 2. Módulo ADMINISTRADOR
      {
        path: 'users',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[] },
        loadComponent: () => import('./features/usuarios/pages/users').then((m) => m.Users),
      },
      {
        path: 'roles-permisos',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[] },
        loadComponent: () =>
          import('./features/usuarios/pages/roles-permisos').then((m) => m.RolesPermisos),
      },
      {
        path: 'parametros',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[] },
        loadComponent: () =>
          import('./features/parametros/pages/parametros').then((m) => m.Parametros),
      },
      {
        path: 'calendario',
        canActivate: [permissionGuard],
        data: { permission: 'PARAMETROS_SISTEMA_CONSULTAR' },
        loadComponent: () =>
          import('./features/calendario-fabrica/pages/calendario-fabrica').then(
            (m) => m.CalendarioFabrica
          ),
      },
      {
        path: 'calendario-fabrica',
        canActivate: [permissionGuard],
        data: { permission: 'PARAMETROS_SISTEMA_CONSULTAR' },
        loadComponent: () =>
          import('./features/calendario-fabrica/pages/calendario-fabrica').then(
            (m) => m.CalendarioFabrica
          ),
      },

      // 3. Módulo PLANIFICADOR
      {
        path: 'productos/articulos',
        canActivate: [permissionGuard],
        data: { permission: 'ARTICULOS_CONSULTAR' },
        loadComponent: () =>
          import('./features/articulos/pages/articulos').then((m) => m.ArticulosPage),
      },
      {
        path: 'articulos',
        canActivate: [permissionGuard],
        data: { permission: 'ARTICULOS_CONSULTAR' },
        loadComponent: () =>
          import('./features/articulos/pages/articulos').then((m) => m.ArticulosPage),
      },
      {
        path: 'bom',
        canActivate: [roleGuard],
        data: { roles: ['PLANIFICADOR'] as AppRole[] },
        loadComponent: () => import('./features/bom/pages/bom').then((m) => m.Bom),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
      // Consolidado en pestaña de detalle de artículos (/productos/articulos):
      // {
      //   path: 'planificacion',
      //   canActivate: [roleGuard],
      //   data: { roles: ['PLANIFICADOR'] as AppRole[] },
      //   loadComponent: () =>
      //     import('./features/planificacion/pages/planificacion').then((m) => m.Planificacion),
      // },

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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },

      // 5. Módulo ALMACENERO
      {
        path: 'inventario/almacenes',
        canActivate: [permissionGuard],
        data: { permission: 'ALMACENES_CONSULTAR' },
        loadComponent: () =>
          import('./features/almacenes/pages/almacenes').then((m) => m.AlmacenesPage),
      },
      {
        path: 'almacenes',
        redirectTo: 'inventario/almacenes',
        pathMatch: 'full',
      },
      // Consolidado en modal de ubicaciones dentro de Almacenes (/inventario/almacenes):
      // {
      //   path: 'ubicaciones',
      //   canActivate: [roleGuard],
      //   data: { roles: ['ALMACENERO'] as AppRole[] },
      //   loadComponent: () =>
      //     import('./features/ubicaciones/pages/ubicaciones').then((m) => m.Ubicaciones),
      // },
      {
        path: 'inventario/saldos',
        canActivate: [permissionGuard],
        data: { permission: 'INVENTARIO_CONSULTAR' },
        loadComponent: () =>
          import('./features/inventario/pages/saldos-inventario').then((m) => m.SaldosInventarioPage),
      },
      {
        path: 'inventario',
        redirectTo: 'inventario/saldos',
        pathMatch: 'full',
      },
      {
        path: 'saldos',
        redirectTo: 'inventario/saldos',
        pathMatch: 'full',
      },
      // Consolidado dentro de Saldos de inventario (/inventario/saldos):
      // {
      //   path: 'movimientos',
      //   canActivate: [roleGuard],
      //   data: { roles: ['ALMACENERO'] as AppRole[] },
      //   loadComponent: () =>
      //     import('./features/movimientos/pages/movimientos').then((m) => m.Movimientos),
      // },
      // {
      //   path: 'almacen/movimientos',
      //   redirectTo: 'movimientos',
      //   pathMatch: 'full',
      // },
      // {
      //   path: 'kardex',
      //   canActivate: [roleGuard],
      //   data: { roles: ['ALMACENERO'] as AppRole[] },
      //   loadComponent: () =>
      //     import('./features/movimientos/pages/kardex').then((m) => m.Kardex),
      // },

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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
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
          import('./shared/components/placeholder/placeholder').then((m) => m.PlaceholderFeature),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
