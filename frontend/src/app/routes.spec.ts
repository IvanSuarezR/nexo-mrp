import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, Router } from '@angular/router';
import { describe, expect, it, beforeEach } from 'vitest';
import { routes } from './app.routes';
import { provideLocationMocks } from '@angular/common/testing';

import { AuthService } from '@core/auth/auth.service';
import { authGuard } from '@core/guards/auth.guard';
import { roleGuard } from '@core/guards/role.guard';
import { permissionGuard } from '@core/guards/permission.guard';
import { superAdminGuard } from '@core/guards/super-admin.guard';

import { ALL_ROLES } from '@core/permissions/role.model';

describe('Application Routing Resolution & Security (Fase 5 - Dominios)', () => {
  let router: Router;

  const mockAuthService = {
    isAuthenticated: () => true,
    hasAnyRole: () => true,
    hasRole: () => true,
    hasPermission: () => true,
    hasModule: () => true,
    esSuperAdmin: () => false,
    inicio: () => '/dashboard',
    logout: () => {},
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideLocationMocks(),
        { provide: AuthService, useValue: mockAuthService },
      ],
    });
    router = TestBed.inject(Router);
    await router.initialNavigation();
  });

  function collectRouteChain(snapshot: ActivatedRouteSnapshot): ActivatedRouteSnapshot[] {
    const chain: ActivatedRouteSnapshot[] = [];
    let curr: ActivatedRouteSnapshot | null = snapshot;
    while (curr) {
      chain.push(curr);
      curr = curr.firstChild;
    }
    return chain;
  }

  function getAllGuards(chain: ActivatedRouteSnapshot[]): unknown[] {
    return chain.flatMap((s) => s.routeConfig?.canActivate ?? []);
  }

  interface RouteSecurityTestCase {
    url: string;
    expectedUrl: string;
    expectedGuards: unknown[];
    expectedRoles?: string[];
    expectedPermission?: string;
  }

  const urlTestCases: RouteSecurityTestCase[] = [
    // 1. Pública
    {
      url: '/login',
      expectedUrl: '/login',
      expectedGuards: [],
    },

    // 2. La página de inicio SaaS es pública.
    {
      url: '/',
      expectedUrl: '/',
      expectedGuards: [],
    },

    // 3. Dashboard y Perfil (authGuard en layout padre + roleGuard con ALL_ROLES)
    {
      url: '/saas-admin/tenants',
      expectedUrl: '/saas-admin/tenants',
      expectedGuards: [authGuard, superAdminGuard],
    },
    {
      url: '/dashboard',
      expectedUrl: '/dashboard',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ALL_ROLES,
    },
    {
      url: '/perfil',
      expectedUrl: '/perfil',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ALL_ROLES,
    },
    {
      url: '/profile', // Alias
      expectedUrl: '/perfil',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ALL_ROLES,
    },

    // 4. Dominio Administración (usuarios, roles, parametros, calendario-fabrica)
    {
      url: '/users',
      expectedUrl: '/users',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ['ADMINISTRADOR', 'SUPER_ADMIN'],
    },
    {
      url: '/roles-permisos',
      expectedUrl: '/roles-permisos',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ['ADMINISTRADOR'],
    },
    {
      url: '/parametros',
      expectedUrl: '/parametros',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ['ADMINISTRADOR'],
    },
    {
      url: '/personalizacion',
      expectedUrl: '/personalizacion',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ['ADMINISTRADOR'],
    },
    {
      url: '/calendario-fabrica',
      expectedUrl: '/calendario-fabrica',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PARAMETROS_SISTEMA_CONSULTAR',
    },

    // 5. Dominio Catálogo (artículos, bom)
    {
      url: '/articulos',
      expectedUrl: '/articulos',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'ARTICULOS_CONSULTAR',
    },
    {
      url: '/bom',
      expectedUrl: '/bom',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'BOM_CONSULTAR',
    },

    // 5. Dominio Inventario (almacenes, saldos y alias)
    {
      url: '/inventario/almacenes',
      expectedUrl: '/inventario/almacenes',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'ALMACENES_CONSULTAR',
    },
    {
      url: '/almacenes', // Alias
      expectedUrl: '/inventario/almacenes',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'ALMACENES_CONSULTAR',
    },
    {
      url: '/inventario/saldos',
      expectedUrl: '/inventario/saldos',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'INVENTARIO_CONSULTAR',
    },
    {
      url: '/inventario', // Alias
      expectedUrl: '/inventario/saldos',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'INVENTARIO_CONSULTAR',
    },
    {
      url: '/saldos', // Alias
      expectedUrl: '/inventario/saldos',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'INVENTARIO_CONSULTAR',
    },

    // 6. Dominio MRP (ejecución, políticas, pegging y alias de órdenes/excepciones redirigidos)
    {
      url: '/mrp',
      expectedUrl: '/mrp/ejecucion',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },
    {
      url: '/mrp/ejecucion',
      expectedUrl: '/mrp/ejecucion',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },
    {
      url: '/mrp/politicas-lote',
      expectedUrl: '/mrp/politicas-lote',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },
    {
      url: '/mrp/ordenes-planificadas', // Redirige al detalle de corrida
      expectedUrl: '/mrp/ejecucion',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },
    {
      url: '/mrp/excepciones', // Redirige al detalle de corrida
      expectedUrl: '/mrp/ejecucion',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },
    {
      url: '/mrp/pegging', // Pegging usa permissionGuard (MRP_CONSULTAR)
      expectedUrl: '/mrp/pegging',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MRP_CONSULTAR',
    },

    // 7. Dominio Compras (proveedores y alias)
    {
      url: '/compras/proveedores',
      expectedUrl: '/compras/proveedores',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PROVEEDORES_CONSULTAR',
    },
    {
      url: '/proveedores', // Alias
      expectedUrl: '/compras/proveedores',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PROVEEDORES_CONSULTAR',
    },
    {
      url: '/compras', // Alias
      expectedUrl: '/compras/proveedores',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PROVEEDORES_CONSULTAR',
    },

    // 8. Dominio Producción (pedidos de clientes y alias)
    {
      url: '/produccion/pedidos-clientes',
      expectedUrl: '/produccion/pedidos-clientes',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PEDIDOS_CONSULTAR',
    },
    {
      url: '/pedidos-clientes', // Alias
      expectedUrl: '/produccion/pedidos-clientes',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PEDIDOS_CONSULTAR',
    },
    {
      url: '/produccion', // Alias
      expectedUrl: '/produccion/pedidos-clientes',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'PEDIDOS_CONSULTAR',
    },
    {
      url: '/produccion/mps',
      expectedUrl: '/produccion/mps',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MPS_CONSULTAR',
    },
    {
      url: '/mps', // Alias
      expectedUrl: '/produccion/mps',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MPS_CONSULTAR',
    },
    {
      url: '/produccion/mps/atp',
      expectedUrl: '/produccion/mps/atp',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MPS_CONSULTAR',
    },
    {
      url: '/atp', // Alias
      expectedUrl: '/produccion/mps/atp',
      expectedGuards: [authGuard, permissionGuard],
      expectedPermission: 'MPS_CONSULTAR',
    },

    // 10. Reportes y Analítica
    {
      url: '/reportes',
      expectedUrl: '/reportes',
      expectedGuards: [authGuard, roleGuard],
      expectedRoles: ['ADMINISTRADOR', 'PLANIFICADOR', 'COMPRADOR', 'JEFE_PRODUCCION'],
    },
  ];

  for (const { url, expectedUrl, expectedGuards, expectedRoles, expectedPermission } of urlTestCases) {
    it(`debe resolver "${url}" a "${expectedUrl}" con guards y permisos exactos`, async () => {
      const success = await router.navigateByUrl(url);
      expect(success).toBe(true);
      expect(router.url).toBe(expectedUrl);

      const chain = collectRouteChain(router.routerState.snapshot.root);
      const activeGuards = getAllGuards(chain);
      const mergedData = chain.reduce((acc, s) => ({ ...acc, ...s.data }), {} as Record<string, unknown>);

      // 1. Verificación de guards requeridos
      for (const guard of expectedGuards) {
        expect(activeGuards).toContain(guard);
      }

      // 2. Verificación de exclusión de guards no correspondientes
      if (!expectedGuards.includes(roleGuard)) {
        expect(activeGuards).not.toContain(roleGuard);
      }
      if (!expectedGuards.includes(permissionGuard)) {
        expect(activeGuards).not.toContain(permissionGuard);
      }

      // 3. Verificación de data.roles
      if (expectedRoles) {
        expect(mergedData['roles']).toEqual(expectedRoles);
      } else {
        expect(mergedData['roles']).toBeUndefined();
      }

      // 4. Verificación de data.permission
      if (expectedPermission) {
        expect(mergedData['permission']).toBe(expectedPermission);
      } else {
        expect(mergedData['permission']).toBeUndefined();
      }
    });
  }

  // URLs retiradas y desconocidas regresan a la portada SaaS pública.
  for (const url of [
    '/solicitudes-compra',
    '/ordenes-compra',
    '/ordenes-produccion',
    '/registrar-consumo',
  ]) {
    it(`debe redirigir "${url}" (retirada) a la portada`, async () => {
      const success = await router.navigateByUrl(url);
      expect(success).toBe(true);
      expect(router.url).toBe('/');
    });
  }

  it('debe redirigir URLs desconocidas a la portada pública ("/")', async () => {
    const success = await router.navigateByUrl('/ruta-inexistente');
    expect(success).toBe(true);
    expect(router.url).toBe('/');
  });
});
