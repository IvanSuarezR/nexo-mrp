import { ALL_ROLES, AppRole } from '@core/permissions/role.model';
import { Permissions } from '@core/permissions/permission.constants';

export interface NavItem {
  label: string;
  tooltip?: string;
  route: string;
  iconPaths: string[];
  roles?: AppRole[];
  permission?: string;
  exactMatch?: boolean;
  isPlaceholder?: boolean;
  children?: NavItem[];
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
    title: 'General',
    items: [
      {
        label: 'Tablero',
        tooltip: 'Tablero',
        route: '/dashboard',
        roles: ALL_ROLES,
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
        iconPaths: [
          'M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9',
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
        label: 'Calendario',
        tooltip: 'Calendario de fábrica',
        route: '/calendario-fabrica',
        permission: Permissions.PARAMETROS_SISTEMA_CONSULTAR,
        iconPaths: [
          'M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z',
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
        iconPaths: [
          'M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4',
        ],
      },
      {
        label: 'Estructuras (BOM)',
        tooltip: 'Estructuras (BOM)',
        route: '/bom',
        permission: Permissions.BOM_CONSULTAR,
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
        iconPaths: [
          'M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z',
        ],
      },
      {
        label: 'Solicitudes Compra',
        tooltip: 'Solicitudes de compra',
        route: '/solicitudes-compra',
        roles: ['COMPRADOR'],
        isPlaceholder: true,
        iconPaths: [
          'M9 12h6m-6 4h6m2 5H7a2 2 0 01-2-2V5a2 2 0 012-2h5.586a1 1 0 01.707.293l5.414 5.414a1 1 0 01.293.707V19a2 2 0 01-2 2z',
        ],
      },
      {
        label: 'Órdenes de Compra',
        tooltip: 'Órdenes de compra',
        route: '/ordenes-compra',
        roles: ['COMPRADOR'],
        isPlaceholder: true,
        iconPaths: [
          'M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z',
        ],
      },
    ],
  },
  {
    title: 'Inventarios',
    items: [
      {
        label: 'Almacenes',
        tooltip: 'Almacenes',
        route: '/almacenes',
        permission: Permissions.ALMACENES_CONSULTAR,
        iconPaths: [
          'M19 21V5a2 2 0 00-2-2H7a2 2 0 00-2 2v16m14 0h2m-2 0h-5m-9 0H3m2 0h5M9 7h1m-1 4h1m4-4h1m-1 4h1m-5 10v-5a1 1 0 011-1h2a1 1 0 011 1v5m-4 0h4',
        ],
      },
      {
        label: 'Saldos de inventario',
        tooltip: 'Saldos de inventario',
        route: '/inventario/saldos',
        permission: Permissions.INVENTARIO_CONSULTAR,
        iconPaths: [
          'M20 7l-8-4-8 4m16 0l-8 4m8-4v10l-8 4m0-10L4 7m8 4v10M4 7v10l8 4',
        ],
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
        iconPaths: [
          'M16 11V7a4 4 0 00-8 0v4M5 9h14l1 12H4L5 9z',
        ],
      },
      {
        label: 'Demanda y MPS',
        tooltip: 'Demanda y MPS',
        route: '/produccion/mps',
        permission: Permissions.MPS_CONSULTAR,
        iconPaths: [
          'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z',
        ],
      },
      {
        label: 'ATP (Promesa)',
        tooltip: 'ATP (Capacidad de Promesa)',
        route: '/produccion/mps/atp',
        permission: Permissions.MPS_CONSULTAR,
        iconPaths: [
          'M9 12l2 2 4-4m6 2a9 9 0 11-18 0 9 9 0 0118 0z',
        ],
      },
      {
        label: 'Órdenes Producción',
        tooltip: 'Órdenes de producción',
        route: '/ordenes-produccion',
        roles: ['JEFE_PRODUCCION', 'OPERADOR_DE_PLANTA'],
        isPlaceholder: true,
        iconPaths: [
          'M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10',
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
        roles: ['PLANIFICADOR'],
        iconPaths: [
          'M14.752 11.168l-3.197-2.132A1 1 0 0010 9.87v4.263a1 1 0 001.555.832l3.197-2.132a1 1 0 000-1.664z',
          'M21 12a9 9 0 11-18 0 9 9 0 0118 0z',
        ],
      },
      {
        label: 'Políticas de lote',
        tooltip: 'Políticas de lote',
        route: '/mrp/politicas-lote',
        roles: ['PLANIFICADOR'],
        iconPaths: [
          'M12 6V4m0 2a2 2 0 100 4m0-4a2 2 0 110 4m-6 8a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4m6 6v10m6-2a2 2 0 100-4m0 4a2 2 0 110-4m0 4v2m0-6V4',
        ],
      },
      {
        label: 'Órdenes planificadas',
        tooltip: 'Órdenes planificadas',
        route: '/mrp/ordenes-planificadas',
        roles: ['PLANIFICADOR'],
        iconPaths: [
          'M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z',
        ],
      },
      {
        label: 'Excepciones',
        tooltip: 'Excepciones',
        route: '/mrp/excepciones',
        roles: ['PLANIFICADOR'],
        iconPaths: [
          'M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z',
        ],
      },
      {
        label: 'Pegging',
        tooltip: 'Pegging (rastreo de origen)',
        route: '/mrp/pegging',
        permission: Permissions.MRP_CONSULTAR,
        iconPaths: [
          'M9 5H7a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2V7a2 2 0 00-2-2h-2M9 5a2 2 0 002 2h2a2 2 0 002-2M9 5a2 2 0 012-2h2a2 2 0 012 2m-3 7h3m-3 4h3m-6-4h.01M9 16h.01',
        ],
      },
    ],
  },
  {
    title: 'Operación Planta',
    items: [
      {
        label: 'Registrar Consumo',
        tooltip: 'Registrar consumo',
        route: '/registrar-consumo',
        roles: ['OPERADOR_DE_PLANTA'],
        isPlaceholder: true,
        iconPaths: [
          'M12 9v3m0 0v3m0-3h3m-3 0H9m12 0a9 9 0 11-18 0 9 9 0 0118 0z',
        ],
      },
    ],
  },
  {
    title: 'Reportes',
    items: [
      {
        label: 'Reportes',
        tooltip: 'Reportes y Analítica',
        route: '/reportes',
        roles: ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'],
        isPlaceholder: false,
        iconPaths: [
          'M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z',
        ],
      },
    ],
  },
];

/**
 * Comprueba si un ítem del menú es visible para los roles y permisos del usuario.
 * Regla FASE 5d:
 * 1. Bypass de ADMINISTRADOR: Si userRoles incluye 'ADMINISTRADOR', siempre true.
 * 2. Si el ítem define 'permission', la visibilidad la decide auth.hasPermission / userPermissions.
 * 3. Si el ítem define 'roles', el criterio actual por rol (any-of).
 * 4. Si no define ni 'permission' ni 'roles', es visible por defecto.
 */
export function isNavItemVisible(
  item: NavItem,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = []
): boolean {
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
 * Regla FASE 4: Un grupo es visible si el usuario tiene acceso a AL MENOS UNO de sus ítems.
 */
export function isNavGroupVisible(
  group: NavGroup,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = []
): boolean {
  return group.items.some((item) => isNavItemVisible(item, userRoles, userPermissions));
}

/**
 * Retorna los ítems visibles de un grupo para los roles y permisos del usuario.
 */
export function getVisibleNavItems(
  group: NavGroup,
  userRoles: (AppRole | string)[],
  userPermissions: string[] | ((permission: string) => boolean) = []
): NavItem[] {
  return group.items.filter((item) => isNavItemVisible(item, userRoles, userPermissions));
}
