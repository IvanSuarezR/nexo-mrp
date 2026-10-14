import { describe, expect, it } from 'vitest';
import {
  SIDEBAR_MENU,
  getVisibleNavItems,
  isNavGroupVisible,
} from './sidebar-menu.config';
import { AppRole } from '@core/permissions/role.model';

describe('Sidebar Menu Configuration & Visibility Rules (Fase 4)', () => {
  function getVisibleRoutesForRoles(roles: AppRole[]): string[] {
    return SIDEBAR_MENU.filter((group) => isNavGroupVisible(group, roles))
      .flatMap((group) => getVisibleNavItems(group, roles))
      .map((item) => item.route);
  }

  function getVisibleLabelsForRoles(roles: AppRole[]): string[] {
    return SIDEBAR_MENU.filter((group) => isNavGroupVisible(group, roles))
      .flatMap((group) => getVisibleNavItems(group, roles))
      .map((item) => item.label);
  }

  it('ADMINISTRADOR ve todos los grupos e ítems del menú mediante el bypass de superusuario', () => {
    const roles: AppRole[] = ['ADMINISTRADOR'];
    const labels = getVisibleLabelsForRoles(roles);
    const routes = getVisibleRoutesForRoles(roles);
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map((g) => g.title);

    // Debe ver todos los grupos definidos en SIDEBAR_MENU
    expect(visibleGroups).toEqual(SIDEBAR_MENU.map((g) => g.title));
    expect(visibleGroups.length).toBe(8);

    // Debe ver la totalidad de los 18 ítems del menú
    const allExpectedLabels = SIDEBAR_MENU.flatMap((g) => g.items.map((i) => i.label));
    expect(labels).toEqual(allExpectedLabels);
    expect(labels.length).toBe(18);

    // Verificación explícita de rutas e ítems que antes no veía
    expect(labels).toContain('Artículos');
    expect(routes).toContain('/articulos');
    expect(labels).toContain('Estructuras (BOM)');
    expect(routes).toContain('/bom');
    expect(labels).toContain('Proveedores');
    expect(routes).toContain('/proveedores');
    expect(labels).toContain('Almacenes');
    expect(routes).toContain('/almacenes');
    expect(labels).toContain('Saldos de inventario');
    expect(routes).toContain('/inventario/saldos');
    expect(labels).toContain('Registrar Consumo');
    expect(routes).toContain('/registrar-consumo');
  });

  it('PLANIFICADOR ve 5 ítems incluyendo Demanda y MPS y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['PLANIFICADOR'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Artículos',
      'Estructuras (BOM)',
      'Demanda y MPS', // ¡Ahora visible en Producción!
      'Reportes',
    ]);
    expect(labels.length).toBe(5);
    // El bypass de ADMINISTRADOR no se filtra a PLANIFICADOR
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Registrar Consumo');
  });

  it('COMPRADOR ve sus 5 ítems asignados y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['COMPRADOR'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Proveedores',
      'Solicitudes Compra',
      'Órdenes de Compra',
      'Reportes',
    ]);
    expect(labels.length).toBe(5);
    // El bypass de ADMINISTRADOR no se filtra a COMPRADOR
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Órdenes Producción');
  });

  it('ALMACENERO ve sus 3 ítems asignados y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['ALMACENERO'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Almacenes',
      'Saldos de inventario',
    ]);
    expect(labels.length).toBe(3);
    // El bypass de ADMINISTRADOR no se filtra a ALMACENERO
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Órdenes Producción');
    expect(labels).not.toContain('Reportes');
  });

  it('JEFE_PRODUCCION ve sus 6 ítems asignados y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['JEFE_PRODUCCION'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Órdenes Producción',
      'Reportes',
    ]);
    expect(labels.length).toBe(6);
    // El bypass de ADMINISTRADOR no se filtra a JEFE_PRODUCCION
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Usuarios');
    expect(labels).not.toContain('Solicitudes Compra');
  });

  it('OPERADOR_DE_PLANTA ve 3 ítems incluyendo Órdenes Producción y no ve módulos ajenos', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Órdenes Producción', // ¡Ahora visible en Producción!
      'Registrar Consumo',
    ]);
    expect(labels.length).toBe(3);
    // El bypass de ADMINISTRADOR no se filtra a OPERADOR_DE_PLANTA
    expect(labels).not.toContain('Artículos');
    expect(labels).not.toContain('Almacenes');
    expect(labels).not.toContain('Proveedores');
    expect(labels).not.toContain('Usuarios');
  });

  it('Usuario MULTI-ROL (PLANIFICADOR + JEFE_PRODUCCION) ve la unión de 8 ítems', () => {
    const roles: AppRole[] = ['PLANIFICADOR', 'JEFE_PRODUCCION'];
    const labels = getVisibleLabelsForRoles(roles);

    expect(labels).toEqual([
      'Tablero',
      'Artículos',
      'Estructuras (BOM)',
      'Pedidos Clientes',
      'Demanda y MPS',
      'ATP (Promesa)',
      'Órdenes Producción',
      'Reportes',
    ]);
    expect(labels.length).toBe(8);
  });

  it('Grupos vacíos no son visibles', () => {
    const roles: AppRole[] = ['OPERADOR_DE_PLANTA'];
    const visibleGroups = SIDEBAR_MENU.filter((g) => isNavGroupVisible(g, roles)).map(
      (g) => g.title
    );

    // Debe ver General, Producción y Operación Planta; NO debe ver Compras, Inventarios ni Admin
    expect(visibleGroups).toContain('General');
    expect(visibleGroups).toContain('Producción');
    expect(visibleGroups).toContain('Operación Planta');
    expect(visibleGroups).not.toContain('Administración');
    expect(visibleGroups).not.toContain('Compras');
    expect(visibleGroups).not.toContain('Inventarios');
  });

  it('Usuario sin roles no ve ningún ítem con restricción', () => {
    const labels = getVisibleLabelsForRoles([]);
    expect(labels.length).toBe(0);
  });
});
