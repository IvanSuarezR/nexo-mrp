import { AppRole, normalizeRole } from '@core/permissions/role.model';
import { Permissions } from '@core/permissions/permission.constants';

export interface NavItem {
  label: string;
  tooltip?: string;
  route: string;
  iconPaths: string[];
  roles?: AppRole[];
  permission?: string;
  exactMatch?: boolean;
  children?: NavItem[];
  requiredModule?: string;
}

export interface NavGroup {
  title: string;
  items: NavItem[];
}

/** Compatibilidad retroactiva con nombres anteriores */
export type SidebarMenuItem = NavItem;
export type SidebarSection = NavGroup;

export const SIDEBAR_MENU: NavGroup[] = [
  {
    title: 'Plataforma',
    items: [
      {
        label: 'Consola SaaS (Superadmin)',
        tooltip: 'Empresas, suscripciones y pagos',
        route: '/saas-admin/tenants',
        roles: ['SUPER_ADMIN'],
        iconPaths: [
          'M3 7h18M5 7v12h14V7M9 7V4h6v3m-5 5h4m-4 4h4',
        ],
      },
      {
        label: 'Planes',
        tooltip: 'Precios, límites y módulos de cada plan',
        route: '/saas-admin/planes',
        roles: ['SUPER_ADMIN'],
        iconPaths: ['M4 6h16M4 12h16M4 18h10'],
      },
      {
        label: 'Pagos',
        tooltip: 'Cobros y comprobantes de todas las empresas',
        route: '/saas-admin/pagos',
        roles: ['SUPER_ADMIN'],
        iconPaths: ['M3 10h18M5 6h14a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2V8a2 2 0 012-2zm2 9h3'],
      },
      {
        label: 'Bitácoras',
        tooltip: 'Bitácoras de las empresas y de la plataforma',
        route: '/saas-admin/bitacoras',
        roles: ['SUPER_ADMIN'],
        iconPaths: [
          'M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4',
        ],
      },
      {
        label: 'Usuarios de plataforma',
        tooltip: 'Cuentas del equipo de NexoMRP',
        route: '/users',
        roles: ['SUPER_ADMIN'],
        iconPaths: [
          'M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z',
        ],
      },
      {
        label: 'Ajustes de la plataforma',
        tooltip: 'Cobros, registro de empresas, avisos y servicios',
        route: '/saas-admin/ajustes',
        roles: ['SUPER_ADMIN'],
        iconPaths: ['M12 6V4m0 16v-2m6-6h2M4 12h2m10.2-4.2l1.4-1.4M6.4 17.6l1.4-1.4m0-8.4L6.4 6.4m11.2 11.2l-1.4-1.4M15 12a3 3 0 11-6 0 3 3 0 016 0z'],
      },
      {
        label: 'Configuración',
        tooltip: 'Tu apariencia y tu cuenta',
        route: '/configuracion',
        roles: ['SUPER_ADMIN'],
        iconPaths: [
          'M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z',
          'M15 12a3 3 0 11-6 0 3 3 0 016 0z',
        ],
      },
    ],
  },
  {
    title: 'General',
    items: [
      {
        label: 'Tablero',
        tooltip: 'Tablero',
        route: '/dashboard',
        // Lo ve cualquier usuario de empresa, también con roles propios; el Super Admin no
        // (solo ve las opciones que nombran su rol).
        exactMatch: true,
        iconPaths: [
          'M4 5a1 1 0 011-1h4a1 1 0 011 1v5a1 1 0 01-1 1H5a1 1 0 01-1-1V5zm10 0a1 1 0 011-1h4a1 1 0 011 1v2a1 1 0 01-1 1h-4a1 1 0 01-1-1V5zM4 15a1 1 0 011-1h4a1 1 0 011 1v4a1 1 0 01-1 1H5a1 1 0 01-1-1v-4zm10-4a1 1 0 011-1h4a1 1 0 011 1v8a1 1 0 01-1 1h-4a1 1 0 01-1-1v-8z',
        ],
      },
      {
        label: 'Notificaciones',
        tooltip: 'Notificaciones y Alertas',
        route: '/notificaciones',
        permission: Permissions.NOTIFICACIONES_CONSULTAR,
        requiredModule: 'NOTIFICACIONES',
        iconPaths: [
          'M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9',
        ],
      },
      {
        label: 'Configuración',
        tooltip: 'Tu apariencia, tu cuenta y la personalización',
        route: '/configuracion',
        // Para cualquier usuario de empresa: modo oscuro y cuenta propia.
        iconPaths: [
          'M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4',
        ],
      },
    ],
  },
  {
    title: 'Administración',
    items: [
      {
        label: 'Usuarios',
        tooltip: 'Usuarios',
        route: '/users',
        roles: ['ADMINISTRADOR'],
        iconPaths: [
          'M12 4.354a4 4 0 110 5.292M15 21H3v-1a6 6 0 0112 0v1zm0 0h6v-1a6 6 0 00-9-5.197M13 7a4 4 0 11-8 0 4 4 0 018 0z',
        ],
      },
      {
        label: 'Roles y permisos',
        tooltip: 'Roles y permisos',
        route: '/roles-permisos',
        roles: ['ADMINISTRADOR'],
        iconPaths: [
          'M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z',
        ],
      },
      {
        label: 'Bitácora',
        tooltip: 'Bitácora de auditoría',
        route: '/bitacora',
        roles: ['ADMINISTRADOR'],
        iconPaths: [
          'M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4',
        ],
      },
      {
        label: 'Respaldos',
        tooltip: 'Respaldos y restauración',
        route: '/respaldos',
        roles: ['ADMINISTRADOR'],
        requiredModule: 'RESPALDOS',
        iconPaths: [
          'M4 7v10c0 2.21 3.582 4 8 4s8-1.79 8-4V7M4 7c0 2.21 3.582 4 8 4s8-1.79 8-4M4 7c0-2.21 3.582-4 8-4s8 1.79 8 4m0 5c0 2.21-3.582 4-8 4s-8-1.79-8-4',
        ],
      },
      {
        label: 'Parámetros',
        tooltip: 'Parámetros del sistema',
        route: '/parametros',
        roles: ['ADMINISTRADOR'],
        iconPaths: [
          'M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z',
          'M15 12a3 3 0 11-6 0 3 3 0 016 0z',
        ],
      },
      {
        label: 'Personalización',
        tooltip: 'Personalización del espacio de trabajo',
        route: '/personalizacion',
        // El Admin y los roles propios con el permiso de personalizar.
        permission: Permissions.PERSONALIZACION_EDITAR,
        iconPaths: ['M12 3v2m0 14v2m9-9h-2M5 12H3m15.364 6.364-1.414-1.414M7.05 7.05 5.636 5.636m12.728 0L16.95 7.05M7.05 16.95l-1.414 1.414'],
      },
      {
        label: 'Calendario',
        tooltip: 'Calendario de fábrica',
        route: '/calendario-fabrica',
        permission: Permissions.PARAMETROS_SISTEMA_CONSULTAR,
        iconPaths: [
          'M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z',
        ],
      },
      {
        label: 'Suscripción',
        tooltip: 'Mi suscripción y plan',
        route: '/administracion/suscripcion',
        roles: ['ADMINISTRADOR'],
        iconPaths: [
          'M3 10h18M7 15h1m4 0h1m-7 4h12a3 3 0 003-3V8a3 3 0 00-3-3H6a3 3 0 00-3 3v8a3 3 0 003 3z',
        ],
      },
    ],
  },
  {
    title: 'Productos y BOM',
    items: [
      {
        label: 'Artículos',
        tooltip: 'Artículos',
        route: '/articulos',
        permission: Permissions.ARTICULOS_CONSULTAR,
        requiredModule: 'CATALOGO',
        iconPaths: [
          'M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4',
        ],
      },
      {
        label: 'Estructuras (BOM)',
        tooltip: 'Estructuras (BOM)',
        route: '/bom',
        permission: Permissions.BOM_CONSULTAR,
        requiredModule: 'CATALOGO',
        iconPaths: ['M4 6h16M4 10h16M4 14h16M4 18h16'],
      },
    ],
  },
  {
    title: 'Compras',
    items: [
      {
        label: 'Proveedores',
        tooltip: 'Proveedores',
        route: '/compras/proveedores',
        permission: Permissions.PROVEEDORES_CONSULTAR,
        requiredModule: 'PROVEEDORES',
        iconPaths: [
          'M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z',
        ],
      },
      {
        label: 'Órdenes de compra',
        tooltip: 'Órdenes de compra: aprobar, recibir y evaluar proveedores',
        route: '/compras/ordenes',
        permission: Permissions.COMPRAS_CONSULTAR,
        requiredModule: 'PROVEEDORES',
        iconPaths: ['M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z'],
      },
    ],
  },
  {
    title: 'Inventarios',
    items: [
      {
        label: 'Almacenes',
        tooltip: 'Almacenes',
        route: '/inventario/almacenes',
        permission: Permissions.ALMACENES_CONSULTAR,
        requiredModule: 'INVENTARIOS',
        iconPaths: [
          'M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4',
        ],
      },
      {
        label: 'Saldos de inventario',
        tooltip: 'Saldos de inventario',
        route: '/inventario/saldos',
        permission: Permissions.INVENTARIO_CONSULTAR,
        requiredModule: 'INVENTARIOS',
        iconPaths: [
          'M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4',
        ],
      },
      {
        label: 'Inventario físico',
        tooltip: 'Contar el almacén y ajustar diferencias',
        route: '/inventario/fisico',
        permission: Permissions.INVENTARIO_CONSULTAR,
        requiredModule: 'INVENTARIOS',
        iconPaths: ['M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-6 9l2 2 4-4'],
      },
    ],
  },
  {
    title: 'Producción',
    items: [
      {
        label: 'Pedidos Clientes',
        tooltip: 'Pedidos de clientes',
        route: '/produccion/pedidos-clientes',
        permission: Permissions.PEDIDOS_CONSULTAR,
        requiredModule: 'DEMANDA_PEDIDOS',
        iconPaths: [
          'M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z',
        ],
      },
      {
        label: 'Demanda y MPS',
        tooltip: 'Demanda y MPS',
        route: '/produccion/mps',
        permission: Permissions.MPS_CONSULTAR,
        requiredModule: 'MPS',
        iconPaths: [
          'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z',
        ],
      },
      {
        label: 'Órdenes de producción',
        tooltip: 'Órdenes de producción: liberar, cerrar y mermas',
        route: '/produccion/ordenes',
        permission: Permissions.PRODUCCION_CONSULTAR,
        requiredModule: 'PRODUCCION_BASICA',
        iconPaths: [
          'M19.428 15.428a2 2 0 00-1.022-.547l-2.387-.477a6 6 0 00-3.86.517l-.318.158a6 6 0 01-3.86.517L6.05 15.21a2 2 0 00-1.806.547M8 4h8l-1 1v5.172a2 2 0 00.586 1.414l5 5c1.26 1.26.367 3.414-1.415 3.414H4.828c-1.782 0-2.674-2.154-1.414-3.414l5-5A2 2 0 009 10.172V5L8 4z',
        ],
      },
      {
        label: 'ATP (Promesa)',
        tooltip: 'ATP (Capacidad de Promesa)',
        route: '/produccion/mps/atp',
        permission: Permissions.MPS_CONSULTAR,
        requiredModule: 'MPS',
        iconPaths: [
          'M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z',
        ],
      },
    ],
  },
  {
    title: 'MOTOR MRP',
    items: [
      {
        label: 'Ejecución MRP',
        tooltip: 'Ejecución MRP',
        route: '/mrp/ejecucion',
        permission: Permissions.MRP_CONSULTAR,
        requiredModule: 'MOTOR_MRP',
        iconPaths: [
          'M14.752 11.168l-3.197-2.132A1 1 0 0010 9.87v4.263a1 1 0 001.555.832l3.197-2.132a1 1 0 000-1.664z',
          'M21 12a9 9 0 11-18 0 9 9 0 0118 0z',
        ],
      },
      {
        label: 'Políticas de lote',
        tooltip: 'Políticas de lote',
        route: '/mrp/politicas-lote',
        permission: Permissions.MRP_CONSULTAR,
        requiredModule: 'MOTOR_MRP',
        iconPaths: [
          'M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4',
        ],
      },
      {
        label: 'Pegging',
        tooltip: 'Pegging (rastreo de origen)',
        route: '/mrp/pegging',
        permission: Permissions.MRP_CONSULTAR,
        requiredModule: 'MOTOR_MRP',
        iconPaths: [
          'M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01',
        ],
      },
    ],
  },
  {
    title: 'Informes',
    items: [
      {
        label: 'Reportes',
        tooltip: 'Reportes, consultas QBE y tablero BI',
        route: '/reportes',
        permission: Permissions.REPORTES_CONSULTAR,
        requiredModule: 'REPORTES',
        iconPaths: [
          'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z',
        ],
      },
      {
        label: 'Inteligencia artificial',
        tooltip: 'Pronóstico de demanda, parámetros sugeridos y anomalías',
        route: '/ia',
        permission: Permissions.MPS_CONSULTAR,
        requiredModule: 'REPORTES_IA',
        iconPaths: ['M9.663 17h4.673M12 3v1m6.364 1.636l-.707.707M21 12h-1M4 12H3m3.343-5.657l-.707-.707m2.828 9.9a5 5 0 117.072 0l-.548.547A3.374 3.374 0 0014 18.469V19a2 2 0 11-4 0v-.531c0-.895-.356-1.754-.988-2.386l-.548-.547z'],
      },
    ],
  },
];

/**
 * Comprueba si un ítem del menú es visible para los roles, permisos y módulos del usuario.
 */
export function isNavItemVisible(
  item: NavItem,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = [],
  userModules?: string[] | ((moduleName: string) => boolean)
): boolean {
  // El Super Admin solo ve opciones de plataforma: no trabaja dentro de ninguna empresa.
  if (userRoles.some((role) => normalizeRole(role) === 'SUPER_ADMIN')) {
    return Boolean(item.roles?.some((role) => normalizeRole(role) === 'SUPER_ADMIN'));
  }

  // Gating por módulo contratado por la empresa
  if (item.requiredModule && userModules) {
    if (typeof userModules === 'function') {
      if (!userModules(item.requiredModule)) {
        return false;
      }
    } else if (Array.isArray(userModules) && userModules.length > 0) {
      if (!userModules.includes(item.requiredModule)) {
        return false;
      }
    }
  }

  if (item.roles?.length === 1 && normalizeRole(item.roles[0]) === 'SUPER_ADMIN') {
    return userRoles.some((role) => normalizeRole(role) === 'SUPER_ADMIN');
  }
  if (userRoles && userRoles.includes('ADMINISTRADOR')) {
    return true;
  }
  if (item.permission) {
    if (typeof userPermissions === 'function') {
      return userPermissions(item.permission);
    }
    return userPermissions.includes(item.permission);
  }
  if (item.roles && item.roles.length > 0) {
    if (!userRoles || userRoles.length === 0) {
      return false;
    }
    return item.roles.some((role) => userRoles.includes(role as AppRole));
  }
  return true;
}

/**
 * Comprueba si un grupo es visible.
 * Regla: Un grupo es visible si el usuario tiene acceso a AL MENOS UNO de sus ítems.
 */
export function isNavGroupVisible(
  group: NavGroup,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = [],
  userModules?: string[] | ((moduleName: string) => boolean)
): boolean {
  return group.items.some((item) => isNavItemVisible(item, userRoles, userPermissions, userModules));
}

/**
 * Retorna los ítems visibles de un grupo para los roles, permisos y módulos del usuario.
 */
export function getVisibleNavItems(
  group: NavGroup,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = [],
  userModules?: string[] | ((moduleName: string) => boolean)
): NavItem[] {
  return group.items.filter((item) => isNavItemVisible(item, userRoles, userPermissions, userModules));
}
