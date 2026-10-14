import { AppRole } from '../../core/permissions/role.model';

export interface SidebarMenuItem {
  title: string;
  routerLink: string;
  roles: AppRole[];
  exactMatch?: boolean;
}

export interface SidebarSection {
  title: string;
  roles: AppRole[];
  items: SidebarMenuItem[];
}

export const SIDEBAR_MENU: SidebarSection[] = [
  {
    title: 'GENERAL',
    roles: [
      'ADMINISTRADOR',
      'PLANIFICADOR',
      'COMPRADOR',
      'ALMACENERO',
      'JEFE_PRODUCCION',
      'OPERADOR_DE_PLANTA',
    ],
    items: [
      {
        title: 'Tablero',
        routerLink: '/dashboard',
        roles: [
          'ADMINISTRADOR',
          'PLANIFICADOR',
          'COMPRADOR',
          'ALMACENERO',
          'JEFE_PRODUCCION',
          'OPERADOR_DE_PLANTA',
        ],
        exactMatch: true,
      },
      {
        title: 'Notificaciones',
        routerLink: '/notificaciones',
        roles: ['ADMINISTRADOR', 'PLANIFICADOR'],
      },
    ],
  },
  {
    title: 'ADMINISTRACIÓN',
    roles: ['ADMINISTRADOR'],
    items: [
      { title: 'Usuarios', routerLink: '/users', roles: ['ADMINISTRADOR'] },
      { title: 'Roles y permisos', routerLink: '/roles-permisos', roles: ['ADMINISTRADOR'] },
      { title: 'Parámetros', routerLink: '/parametros', roles: ['ADMINISTRADOR'] },
      { title: 'Calendario', routerLink: '/calendario-fabrica', roles: ['ADMINISTRADOR'] },
    ],
  },
  {
    title: 'PRODUCTOS Y BOM',
    roles: ['PLANIFICADOR'],
    items: [
      { title: 'Artículos', routerLink: '/articulos', roles: ['PLANIFICADOR'] },
      { title: 'Estructuras (BOM)', routerLink: '/bom', roles: ['PLANIFICADOR'] },
    ],
  },
  {
    title: 'COMPRAS',
    roles: ['COMPRADOR'],
    items: [
      { title: 'Proveedores', routerLink: '/proveedores', roles: ['COMPRADOR'] },
      { title: 'Solicitudes Compra', routerLink: '/solicitudes-compra', roles: ['COMPRADOR'] },
      { title: 'Órdenes de Compra', routerLink: '/ordenes-compra', roles: ['COMPRADOR'] },
    ],
  },
  {
    title: 'INVENTARIOS',
    roles: ['ALMACENERO'],
    items: [
      { title: 'Almacenes', routerLink: '/almacenes', roles: ['ALMACENERO'] },
      { title: 'Saldos de inventario', routerLink: '/inventario/saldos', roles: ['ALMACENERO'] },
    ],
  },
  {
    title: 'PRODUCCIÓN',
    roles: ['JEFE_PRODUCCION'],
    items: [
      { title: 'Pedidos Clientes', routerLink: '/pedidos-clientes', roles: ['JEFE_PRODUCCION'] },
      { title: 'Demanda y MPS', routerLink: '/mps', roles: ['PLANIFICADOR', 'JEFE_PRODUCCION'] },
      { title: 'ATP (Promesa)', routerLink: '/atp', roles: ['JEFE_PRODUCCION'] },
      { title: 'Órdenes Producción', routerLink: '/ordenes-produccion', roles: ['JEFE_PRODUCCION', 'OPERADOR_DE_PLANTA'] },
    ],
  },
  {
    title: 'OPERACIÓN PLANTA',
    roles: ['OPERADOR_DE_PLANTA'],
    items: [
      { title: 'Registrar Consumo', routerLink: '/registrar-consumo', roles: ['OPERADOR_DE_PLANTA'] },
    ],
  },
  {
    title: 'REPORTES Y ANALÍTICA',
    roles: ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'],
    items: [
      {
        title: 'Reportes',
        routerLink: '/reportes',
        roles: ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'],
      },
    ],
  },
];
