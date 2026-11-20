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

  it('ADMINISTRADOR ve todos los grupos e ítems del menú (los 8 grupos) mediante bypass', () => {
    const roles: AppRole[] = ['ADMINISTRADOR'];
    const labels = getVisibleLabels(roles);
    const routes = getVisibleRoutes(roles);
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map(
      (g) => g.title,
    );

    // La consola SaaS queda reservada a SUPER_ADMIN y no forma parte del menú administrativo.
    const gruposAdministrativos = SIDEBAR_MENU
      .filter((group) =>
        group.items.some(
          (item) => item.roles?.length !== 1 || item.roles[0] !== 'SUPER_ADMIN',
        ),
      )
      .map((group) => group.title);
    expect(visibleGroups).toEqual(gruposAdministrativos);
    expect(visibleGroups.length).toBe(8);

    // Debe ver todos los ítems disponibles para roles de empresa.
    const allExpectedLabels = SIDEBAR_MENU
      .flatMap((group) => group.items)
      .filter((item) => item.roles?.length !== 1 || item.roles[0] !== 'SUPER_ADMIN')
      .map((item) => item.label);
    expect(labels).toEqual(allExpectedLabels);
    // 23 de los Sprint 1 a Especial y 4 del Sprint 3: órdenes de compra y de producción, inventario físico e IA.
    expect(labels.length).toBe(27);
    expect(routes).toContain('/compras/ordenes');
    expect(routes).toContain('/produccion/ordenes');
    expect(routes).toContain('/inventario/fisico');
    expect(routes).toContain('/ia');
    expect(routes).toContain('/respaldos');
    expect(routes).toContain('/bitacora');
    expect(labels).not.toContain('Consola SaaS (Superadmin)');
    expect(labels).toContain('Personalización');
    expect(routes).toContain('/personalizacion');

    // Verificación explícita de rutas e ítems
    expect(labels).toContain('Artículos');
    expect(routes).toContain('/articulos');
    expect(labels).toContain('Estructuras (BOM)');
    expect(routes).toContain('/bom');
    expect(labels).toContain('Proveedores');
    expect(routes).toContain('/compras/proveedores');
    expect(labels).toContain('Almacenes');
    expect(routes).toContain('/inventario/almacenes');
    expect(labels).toContain('Saldos de inventario');
    expect(routes).toContain('/inventario/saldos');
    expect(labels).toContain('Calendario');
    expect(routes).toContain('/calendario-fabrica');
    expect(labels).toContain('Ejecución MRP');
    expect(routes).toContain('/mrp/ejecucion');
    expect(labels).toContain('Políticas de lote');
    expect(routes).toContain('/mrp/politicas-lote');
    expect(labels).toContain('Pegging');
    expect(routes).toContain('/mrp/pegging');

    // Los placeholders de compras y producción y los stubs de órdenes/excepciones ya no están
    expect(labels).not.toContain('Solicitudes Compra');
    expect(labels).not.toContain('Órdenes de Compra');
    expect(labels).not.toContain('Órdenes Producción');
    expect(labels).not.toContain('Registrar Consumo');
    expect(labels).not.toContain('Órdenes planificadas');
    expect(labels).not.toContain('Excepciones');
  });

  it('SUPER_ADMIN ve la consola SaaS y ADMINISTRADOR de empresa no la ve', () => {
    expect(getVisibleLabels(['SUPER_ADMIN'])).toContain('Consola SaaS (Superadmin)');
    expect(getVisibleRoutes(['SUPER_ADMIN'])).toContain('/saas-admin/tenants');
    expect(getVisibleLabels(['ADMINISTRADOR'])).not.toContain('Consola SaaS (Superadmin)');
  });

  it('SUPER_ADMIN solo ve opciones de plataforma, nunca módulos operativos de una empresa', () => {
    const rutas = getVisibleRoutes(['SUPER_ADMIN']);
    expect(rutas).toEqual([
      '/saas-admin/tenants',
      '/saas-admin/planes',
      '/saas-admin/pagos',
      '/saas-admin/bitacoras',
      '/users',
      '/saas-admin/ajustes',
      '/configuracion',
    ]);
    expect(rutas).not.toContain('/dashboard');
    expect(rutas).not.toContain('/articulos');
    expect(rutas).not.toContain('/mrp/ejecucion');
    expect(rutas).not.toContain('/personalizacion');
  });

  it('un usuario con ALMACENERO + permisos reales ve Almacenes y Saldos y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['ALMACENERO'];
    const permissions = ['ALMACENES_CONSULTAR', 'INVENTARIO_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);
    const routes = getVisibleRoutes(roles, permissions);

    expect(labels).toEqual(['Tablero', 'Configuración', 'Almacenes', 'Saldos de inventario', 'Inventario físico']);
    expect(labels.length).toBe(5);
    expect(routes).toContain('/inventario/almacenes');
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
    expect(routes).not.toContain('/inventario/almacenes');

    expect(labels).not.toContain('Saldos de inventario');
    expect(routes).not.toContain('/inventario/saldos');

    expect(labels).not.toContain('Calendario');
    expect(routes).not.toContain('/calendario-fabrica');
  });

  it('PLANIFICADOR con permisos de catálogo ve Artículos, BOM, Demanda y MPS, MOTOR MRP, y Reportes', () => {
    const roles: AppRole[] = ['PLANIFICADOR'];
    const permissions = [
      'ARTICULOS_CONSULTAR',
      'BOM_CONSULTAR',
      'MPS_CONSULTAR',
      'MRP_CONSULTAR',
      'REPORTES_CONSULTAR',
    ];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Configuración',
      'Artículos',
      'Estructuras (BOM)',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Ejecución MRP',
      'Políticas de lote',
      'Pegging',
      'Reportes',
      'Inteligencia artificial',
    ]);
    expect(labels.length).toBe(11);

    // El bypass de ADMINISTRADOR no se filtra a PLANIFICADOR
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Registrar Consumo');
  });

  it('COMPRADOR ve Proveedores por permiso', () => {
    const roles: AppRole[] = ['COMPRADOR'];
    const permissions = ['PROVEEDORES_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual(['Tablero', 'Configuración', 'Proveedores']);
    expect(labels.length).toBe(3);
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Órdenes Producción');
  });

  it('Reportes requiere permiso: sin REPORTES_CONSULTAR no se ve aunque el rol sea de negocio', () => {
    expect(getVisibleLabels(['COMPRADOR'], ['PROVEEDORES_CONSULTAR'])).not.toContain('Reportes');
    expect(getVisibleLabels(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR'])).not.toContain('Reportes');
    // Un rol propio de la empresa con el permiso sí lo ve.
    expect(getVisibleLabels(['ANALISTA'], ['REPORTES_CONSULTAR'])).toEqual(['Tablero', 'Configuración', 'Reportes']);
  });

  it('Proveedores requiere permiso: un COMPRADOR sin PROVEEDORES_CONSULTAR no lo ve', () => {
    const labels = getVisibleLabels(['COMPRADOR']);
    const routes = getVisibleRoutes(['COMPRADOR']);

    expect(labels).not.toContain('Proveedores');
    expect(routes).not.toContain('/compras/proveedores');
  });

  it('JEFE_PRODUCCION ve sus 4 ítems (Pedidos por permiso) y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['JEFE_PRODUCCION'];
    const permissions = ['PEDIDOS_CONSULTAR', 'MPS_CONSULTAR'];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Configuración',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Inteligencia artificial',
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

  it('OPERADOR_DE_PLANTA solo ve Tablero (las vistas de planta aún no tienen UI)', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const labels = getVisibleLabels(roles);

    expect(labels).toEqual(['Tablero', 'Configuración']);
    expect(labels.length).toBe(2);
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
  });

  it('Usuario MULTI-ROL (PLANIFICADOR + JEFE_PRODUCCION) con permisos de catálogo ve la unión de 10 ítems', () => {
    const roles: AppRole[] = ['PLANIFICADOR', 'JEFE_PRODUCCION'];
    const permissions = [
      'ARTICULOS_CONSULTAR',
      'BOM_CONSULTAR',
      'PEDIDOS_CONSULTAR',
      'MPS_CONSULTAR',
      'MRP_CONSULTAR',
      'REPORTES_CONSULTAR',
    ];
    const labels = getVisibleLabels(roles, permissions);

    expect(labels).toEqual([
      'Tablero',
      'Configuración',
      'Artículos',
      'Estructuras (BOM)',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Ejecución MRP',
      'Políticas de lote',
      'Pegging',
      'Reportes',
      'Inteligencia artificial',
    ]);
    expect(labels.length).toBe(12);
  });

  it('Grupos vacíos no son visibles', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map(
      (g) => g.title,
    );

    // Operación Planta quedó sin ítems en la Etapa 7; solo ve General
    expect(visibleGroups).toEqual(['General']);
    expect(visibleGroups).not.toContain('Administración');
    expect(visibleGroups).not.toContain('Compras');
    expect(visibleGroups).not.toContain('Inventarios');
    expect(visibleGroups).not.toContain('MOTOR MRP');
    expect(visibleGroups).not.toContain('Operación Planta');
  });

  it('Usuario sin roles ni permisos no ve ningún ítem con restricción (Tablero y Configuración)', () => {
    const labels = getVisibleLabels([], []);
    expect(labels).toEqual(['Tablero', 'Configuración']);
  });

  it('Personalización se ve con el permiso de personalizar, también con un rol propio', () => {
    expect(getVisibleLabels(['DISENO'], ['PERSONALIZACION_EDITAR'])).toContain('Personalización');
    expect(getVisibleLabels(['ALMACENERO'], ['INVENTARIO_CONSULTAR'])).not.toContain('Personalización');
  });
});
