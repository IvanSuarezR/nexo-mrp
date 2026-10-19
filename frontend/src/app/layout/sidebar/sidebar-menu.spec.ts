import { describe, expect, it } from 'vitest';
import { SIDEBAR_MENU, getVisibleNavItems, isNavGroupVisible } from './sidebar-menu.config';
import { AppRole } from '@core/permissions/role.model';

describe('Sidebar Menu Configuration & Visibility Rules (Fase 5d - Permisos y Roles)', () => {
  function getVisibleRoutes(roles: (AppRole | string)[], permissions: string[] = []): string[] {
    return SIDEBAR_MENU.filter((group) => isNavGroupVisible(group, roles, permissions))
      .flatMap((group) => getVisibleNavItems(group, roles, permissions))
      .map((item) => item.route);
  }

  function getVisibleLabels(roles: (AppRole | string)[], permissions: string[] = []): string[] {
    return SIDEBAR_MENU.filter((group) => isNavGroupVisible(group, roles, permissions))
      .flatMap((group) => getVisibleNavItems(group, roles, permissions))
      .map((item) => item.label);
  }

  it('ADMINISTRADOR ve todos los grupos e ítems del menú (los 9 grupos) mediante bypass', () => {
    const roles: AppRole[] = ['ADMINISTRADOR'];
    const labels = getVisibleLabels(roles);
    const routes = getVisibleRoutes(roles);
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map(
      (g) => g.title,
    );

    // Debe ver todos los 9 grupos definidos en SIDEBAR_MENU
    expect(visibleGroups).toEqual(SIDEBAR_MENU.map((g) => g.title));
    expect(visibleGroups.length).toBe(9);

    // Debe ver la totalidad de los 24 ítems del menú
    const allExpectedLabels = SIDEBAR_MENU.flatMap((g) => g.items.map((i) => i.label));
    expect(labels).toEqual(allExpectedLabels);
    expect(labels.length).toBe(24);

    // Verificación explícita de rutas e ítems
    expect(labels).toContain('Artículos');
    expect(routes).toContain('/articulos');
    expect(labels).toContain('Estructuras (BOM)');
    expect(routes).toContain('/bom');
    expect(labels).toContain('Proveedores');
    expect(routes).toContain('/compras/proveedores');
    expect(labels).toContain('Almacenes');
    expect(routes).toContain('/almacenes');
    expect(labels).toContain('Saldos de inventario');
    expect(routes).toContain('/inventario/saldos');
    expect(labels).toContain('Registrar Consumo');
    expect(routes).toContain('/registrar-consumo');
    expect(labels).toContain('Calendario');
    expect(routes).toContain('/calendario-fabrica');
    expect(labels).toContain('Ejecución MRP');
    expect(routes).toContain('/mrp/ejecucion');
    expect(labels).toContain('Políticas de lote');
    expect(routes).toContain('/mrp/politicas-lote');
    expect(labels).toContain('Órdenes planificadas');
    expect(routes).toContain('/mrp/ordenes-planificadas');
    expect(labels).toContain('Excepciones');
    expect(routes).toContain('/mrp/excepciones');
    expect(labels).toContain('Pegging');
    expect(routes).toContain('/mrp/pegging');
  });

  it('un usuario con ALMACENERO + permisos reales ve Almacenes y Saldos y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['ALMACENERO'];
    const permissions = ['ALMACENES_CONSULTAR', 'INVENTARIO_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);
    const routes = getVisibleRoutes(roles, permissions);

    expect(labels).toEqual(['Tablero', 'Almacenes', 'Saldos de inventario']);
    expect(labels.length).toBe(3);
    expect(routes).toContain('/almacenes');
    expect(routes).toContain('/inventario/saldos');

    // El bypass de ADMINISTRADOR no se filtra a ALMACENERO
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Estructuras (BOM)');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Órdenes Producción');
    expect(labels).not.toContain('Reportes');
  });

  it('un usuario con rol personalizado que SOLO tenga ARTICULOS_CONSULTAR ve Artículos y no ve BOM ni Almacenes', () => {
    const roles = ['AUDITOR_CATALOGO'];
    const permissions = ['ARTICULOS_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);
    const routes = getVisibleRoutes(roles, permissions);

    expect(labels).toContain('Artículos');
    expect(routes).toContain('/articulos');

    expect(labels).not.toContain('Estructuras (BOM)');
    expect(routes).not.toContain('/bom');

    expect(labels).not.toContain('Almacenes');
    expect(routes).not.toContain('/almacenes');

    expect(labels).not.toContain('Saldos de inventario');
    expect(routes).not.toContain('/inventario/saldos');

    expect(labels).not.toContain('Calendario');
    expect(routes).not.toContain('/calendario-fabrica');
  });

  it('PLANIFICADOR con permisos de catálogo ve Artículos, BOM, Demanda y MPS, MOTOR MRP, y Reportes', () => {
    const roles: AppRole[] = ['PLANIFICADOR'];
    const permissions = ['ARTICULOS_CONSULTAR', 'BOM_CONSULTAR', 'MPS_CONSULTAR', 'MRP_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Artículos',
      'Estructuras (BOM)',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Ejecución MRP',
      'Políticas de lote',
      'Órdenes planificadas',
      'Excepciones',
      'Pegging',
      'Reportes',
    ]);
    expect(labels.length).toBe(11);

    // El bypass de ADMINISTRADOR no se filtra a PLANIFICADOR
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Registrar Consumo');
  });

  it('COMPRADOR ve Proveedores (por permiso) y sus ítems de compra por rol', () => {
    const roles: AppRole[] = ['COMPRADOR'];
    const permissions = ['PROVEEDORES_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Proveedores',
      'Solicitudes Compra',
      'Órdenes de Compra',
      'Reportes',
    ]);
    expect(labels.length).toBe(5);
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Órdenes Producción');
  });

  it('Proveedores requiere permiso: un COMPRADOR sin PROVEEDORES_CONSULTAR no lo ve', () => {
    const labels = getVisibleLabels(['COMPRADOR']);
    const routes = getVisibleRoutes(['COMPRADOR']);

    expect(labels).not.toContain('Proveedores');
    expect(routes).not.toContain('/compras/proveedores');
  });

  it('JEFE_PRODUCCION ve sus 6 ítems (Pedidos por permiso) y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['JEFE_PRODUCCION'];
    const permissions = ['PEDIDOS_CONSULTAR', 'MPS_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Órdenes Producción',
      'Reportes',
    ]);
    expect(labels.length).toBe(6);
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Solicitudes Compra');
  });

  it('Pedidos Clientes requiere permiso: JEFE_PRODUCCION sin PEDIDOS_CONSULTAR no lo ve', () => {
    const labels = getVisibleLabels(['JEFE_PRODUCCION']);
    const routes = getVisibleRoutes(['JEFE_PRODUCCION']);

    expect(labels).not.toContain('Pedidos Clientes');
    expect(routes).not.toContain('/produccion/pedidos-clientes');
  });

  it('MPS y ATP requieren permiso: JEFE_PRODUCCION sin MPS_CONSULTAR no los ve', () => {
    const labels = getVisibleLabels(['JEFE_PRODUCCION']);
    const routes = getVisibleRoutes(['JEFE_PRODUCCION']);

    expect(labels).not.toContain('Demanda y MPS');
    expect(labels).not.toContain('ATP (Promesa)');
    expect(routes).not.toContain('/produccion/mps');
    expect(routes).not.toContain('/produccion/mps/atp');
  });

  it('Pegging requiere permiso: PLANIFICADOR sin MRP_CONSULTAR no lo ve', () => {
    const labels = getVisibleLabels(['PLANIFICADOR']);
    const routes = getVisibleRoutes(['PLANIFICADOR']);

    expect(labels).not.toContain('Pegging');
    expect(routes).not.toContain('/mrp/pegging');
  });

  it('OPERADOR_DE_PLANTA ve 3 ítems incluyendo Órdenes Producción y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const labels = getVisibleLabels(roles);

    expect(labels).toEqual(['Tablero', 'Órdenes Producción', 'Registrar Consumo']);
    expect(labels.length).toBe(3);
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
  });

  it('Usuario MULTI-ROL (PLANIFICADOR + JEFE_PRODUCCION) con permisos de catálogo ve la unión de 12 ítems', () => {
    const roles: AppRole[] = ['PLANIFICADOR', 'JEFE_PRODUCCION'];
    const permissions = ['ARTICULOS_CONSULTAR', 'BOM_CONSULTAR', 'PEDIDOS_CONSULTAR', 'MPS_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Artículos',
      'Estructuras (BOM)',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Órdenes Producción',
      'Ejecución MRP',
      'Políticas de lote',
      'Órdenes planificadas',
      'Excepciones',
      'Reportes',
    ]);
    expect(labels.length).toBe(12);
  });

  it('Grupos vacíos no son visibles', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map(
      (g) => g.title,
    );

    // Debe ver General, Producción y Operación Planta; NO debe ver Compras, Inventarios, Admin ni MOTOR MRP
    expect(visibleGroups).toContain('General');
    expect(visibleGroups).toContain('Producción');
    expect(visibleGroups).toContain('Operación Planta');
    expect(visibleGroups).not.toContain('Administración');
    expect(visibleGroups).not.toContain('Compras');
    expect(visibleGroups).not.toContain('Inventarios');
    expect(visibleGroups).not.toContain('MOTOR MRP');
  });

  it('Usuario sin roles ni permisos no ve ningún ítem con restricción', () => {
    const labels = getVisibleLabels([], []);
    expect(labels.length).toBe(0);
  });
});
