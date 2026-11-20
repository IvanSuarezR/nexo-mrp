import { Routes } from '@angular/router';
import { authGuard } from '@core/guards/auth.guard';
import { nivelGuard } from '@core/guards/nivel.guard';
import { permissionGuard } from '@core/guards/permission.guard';
import { planModuleGuard } from '@core/guards/plan-module.guard';
import { roleGuard } from '@core/guards/role.guard';
import { superAdminGuard } from '@core/guards/super-admin.guard';
import { Permissions } from '@core/permissions/permission.constants';
import { AppRole } from '@core/permissions/role.model';

export const routes: Routes = [
  {
    path: 'login',
    loadChildren: () => import('./features/auth/auth.routes').then((m) => m.AUTH_ROUTES),
  },
  {
    path: 'recuperar-password',
    loadComponent: () =>
      import('./features/auth/pages/recuperar-password').then((m) => m.RecuperarPasswordPage),
  },
  // Rutas públicas SaaS (sin guard de autenticación)
  {
    path: '',
    loadChildren: () => import('./features/saas/saas.routes').then((m) => m.SAAS_PUBLIC_ROUTES),
  },
  {
    path: '',
    canActivate: [authGuard],
    canActivateChild: [nivelGuard],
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
      // Preferencias propias (apariencia) y acceso a la personalización: para todos los niveles.
      {
        path: 'configuracion',
        data: { title: 'Configuración' },
        loadComponent: () =>
          import('./features/configuracion/pages/configuracion').then((m) => m.ConfiguracionPage),
      },

      // 2. Dominios de Negocio (Fase 5)
      {
        path: '',
        loadChildren: () =>
          import('./features/administracion/administracion.routes').then(
            (m) => m.ADMINISTRACION_ROUTES,
          ),
      },
      // Suscripción SaaS (solo ADMINISTRADOR)
      {
        path: 'administracion/suscripcion',
        canActivate: [roleGuard],
        data: { roles: ['ADMINISTRADOR'] as AppRole[], title: 'Mi Suscripción' },
        loadComponent: () =>
          import('./features/saas/admin/suscripcion/suscripcion').then(
            (m) => m.SuscripcionPage,
          ),
      },
      {
        path: 'saas-admin/tenants',
        canActivate: [superAdminGuard],
        data: { title: 'Empresas y suscripciones' },
        loadComponent: () =>
          import('./features/saas/admin/tenants-dashboard/tenants-dashboard').then(
            (m) => m.TenantsDashboard,
          ),
      },
      {
        path: 'saas-admin/empresas/:id',
        canActivate: [superAdminGuard],
        data: { title: 'Ficha de la empresa' },
        loadComponent: () =>
          import('./features/saas/admin/empresa-detalle/empresa-detalle').then((m) => m.EmpresaDetalle),
      },
      {
        path: 'saas-admin/planes',
        canActivate: [superAdminGuard],
        data: { title: 'Planes' },
        loadComponent: () => import('./features/saas/admin/planes-admin/planes-admin').then((m) => m.PlanesAdmin),
      },
      {
        path: 'saas-admin/pagos',
        canActivate: [superAdminGuard],
        data: { title: 'Pagos' },
        loadComponent: () =>
          import('./features/saas/admin/pagos-plataforma/pagos-plataforma').then((m) => m.PagosPlataforma),
      },
      {
        path: 'saas-admin/ajustes',
        canActivate: [superAdminGuard],
        data: { title: 'Ajustes de la plataforma' },
        loadComponent: () =>
          import('./features/saas/admin/ajustes-plataforma/ajustes-plataforma').then((m) => m.AjustesPlataformaPage),
      },
      {
        path: 'saas-admin/bitacoras',
        canActivate: [superAdminGuard],
        data: { title: 'Bitácoras' },
        loadComponent: () =>
          import('./features/saas/admin/bitacoras/bitacoras').then((m) => m.BitacorasPlataforma),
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
        canActivate: [planModuleGuard],
        data: { requiredModule: 'MOTOR_MRP' },
        loadChildren: () =>
          import('./features/mrp/mrp.routes').then((m) => m.MRP_ROUTES),
      },
      {
        path: '',
        loadChildren: () =>
          import('./features/compras/compras.routes').then((m) => m.COMPRAS_ROUTES),
      },
      {
        path: '',
        loadChildren: () =>
          import('./features/produccion/produccion.routes').then((m) => m.PRODUCCION_ROUTES),
      },

      // 3. Reportes y Analítica
      {
        path: 'reportes',
        canActivate: [permissionGuard, planModuleGuard],
        data: {
          // El servidor exige este permiso en cada consulta de reportes.
          permission: Permissions.REPORTES_CONSULTAR,
          requiredModule: 'REPORTES',
          title: 'Reportes y Analítica',
          description: 'Métricas clave, eficiencia de planta e informes de rendimiento.',
        },
        loadComponent: () =>
          import('./features/reportes/pages/informes.component').then((m) => m.InformesComponent),
      },
      {
        path: 'reportes/inventario-proyectado',
        redirectTo: 'reportes',
        pathMatch: 'full',
      },
      // Sprint 3 (HU-34 a HU-36): pronóstico, parámetros sugeridos y anomalías, con el plan Avanzado.
      {
        path: 'ia',
        canActivate: [permissionGuard, planModuleGuard],
        data: { permission: Permissions.MPS_CONSULTAR, requiredModule: 'REPORTES_IA' },
        loadComponent: () =>
          import('./features/reportes/pages/inteligencia-artificial').then((m) => m.InteligenciaArtificialPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
