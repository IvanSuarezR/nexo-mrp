import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { authGuard } from './auth.guard';
import { roleGuard } from './role.guard';
import { permissionGuard } from './permission.guard';
import { planModuleGuard } from './plan-module.guard';

describe('Guards de Seguridad y Denegación (authGuard, roleGuard, permissionGuard, planModuleGuard)', () => {
  let mockAuthService: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    hasAnyRole: ReturnType<typeof vi.fn>;
    hasPermission: ReturnType<typeof vi.fn>;
    hasModule: ReturnType<typeof vi.fn>;
    inicio: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
  };
  let router: Router;
  const mockState = {} as RouterStateSnapshot;

  beforeEach(() => {
    mockAuthService = {
      isAuthenticated: vi.fn(),
      hasAnyRole: vi.fn(),
      hasPermission: vi.fn(),
      hasModule: vi.fn(),
      inicio: vi.fn().mockReturnValue('/dashboard'),
      logout: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: mockAuthService },
      ],
    });

    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  });

  function createRouteSnapshot(options: {
    path?: string;
    roles?: string[];
    permission?: string;
  }): ActivatedRouteSnapshot {
    return {
      routeConfig: { path: options.path ?? 'test-route' },
      url: [],
      data: {
        ...(options.roles ? { roles: options.roles } : {}),
        ...(options.permission ? { permission: options.permission } : {}),
      },
    } as unknown as ActivatedRouteSnapshot;
  }

  describe('authGuard', () => {
    it('sin sesión => redirige a /login retornando UrlTree hacia /login', () => {
      mockAuthService.isAuthenticated.mockReturnValue(false);

      const result = TestBed.runInInjectionContext(() =>
        authGuard({} as ActivatedRouteSnapshot, mockState)
      );

      expect(result).toBeInstanceOf(UrlTree);
      expect((result as UrlTree).toString()).toBe('/login');
    });

    it('con sesión activa => permite el acceso (retorna true)', () => {
      mockAuthService.isAuthenticated.mockReturnValue(true);

      const result = TestBed.runInInjectionContext(() =>
        authGuard({} as ActivatedRouteSnapshot, mockState)
      );

      expect(result).toBe(true);
    });
  });

  describe('roleGuard', () => {
    it('con un rol que NO está en data.roles => deniega, redirige a /dashboard y retorna false', () => {
      mockAuthService.hasAnyRole.mockReturnValue(false);
      const route = createRouteSnapshot({ roles: ['PLANIFICADOR'] });

      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));

      expect(result).toBe(false);
      expect(router.navigateByUrl).toHaveBeenCalledWith('/dashboard');
    });

    it('con el rol correcto => permite el acceso (retorna true)', () => {
      mockAuthService.hasAnyRole.mockReturnValue(true);
      const route = createRouteSnapshot({ roles: ['PLANIFICADOR'] });

      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));

      expect(result).toBe(true);
      expect(router.navigate).not.toHaveBeenCalled();
    });

    it('el rol ADMINISTRADOR conserva su bypass en hasAnyRole y permite el acceso', () => {
      // Simula que hasAnyRole aplica el bypass para ADMINISTRADOR
      mockAuthService.hasAnyRole.mockImplementation((allowedRoles: string[]) => {
        const userRoles = ['ADMINISTRADOR'];
        return userRoles.includes('ADMINISTRADOR') || allowedRoles.some((r) => userRoles.includes(r));
      });

      const route = createRouteSnapshot({ roles: ['ALMACENERO'] });
      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));

      expect(result).toBe(true);
    });

    it('si la ruta no requiere roles (data.roles ausente o vacío) => permite el paso', () => {
      const route = createRouteSnapshot({});
      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));

      expect(result).toBe(true);
    });

    it('si no tiene permiso para la ruta "dashboard" => cierra sesión y redirige a /login', () => {
      mockAuthService.hasAnyRole.mockReturnValue(false);
      const route = createRouteSnapshot({ path: 'dashboard', roles: ['ADMINISTRADOR'] });

      const result = TestBed.runInInjectionContext(() => roleGuard(route, mockState));

      expect(result).toBe(false);
      expect(mockAuthService.logout).toHaveBeenCalled();
      expect(router.navigate).toHaveBeenCalledWith(['/login']);
    });
  });

  describe('permissionGuard', () => {
    it('sin data.permission => DENIEGA (fallo cerrado), registra console.error claro y redirige a /dashboard', () => {
      const consoleErrorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
      const route = createRouteSnapshot({ path: 'catalogo/articulos' }); // Sin data.permission

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));

      expect(result).toBe(false);
      expect(consoleErrorSpy).toHaveBeenCalledWith(
        expect.stringContaining("[permissionGuard] Acceso denegado: la ruta 'catalogo/articulos' requiere permiso pero no define 'data.permission'")
      );
      expect(router.navigate).toHaveBeenCalledWith(['/dashboard']);
      consoleErrorSpy.mockRestore();
    });

    it('sin el permiso => deniega, redirige a /dashboard y retorna false', () => {
      mockAuthService.hasPermission.mockReturnValue(false);
      const route = createRouteSnapshot({ permission: 'ARTICULOS_CREAR' });

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));

      expect(result).toBe(false);
      expect(router.navigate).toHaveBeenCalledWith(['/dashboard']);
    });

    it('con el permiso => permite el acceso (retorna true)', () => {
      mockAuthService.hasPermission.mockReturnValue(true);
      const route = createRouteSnapshot({ permission: 'ARTICULOS_CONSULTAR' });

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));

      expect(result).toBe(true);
      expect(router.navigate).not.toHaveBeenCalled();
    });

    it('el rol ADMINISTRADOR conserva su bypass en hasPermission y permite el acceso', () => {
      // Simula que hasPermission aplica el bypass para ADMINISTRADOR
      mockAuthService.hasPermission.mockImplementation((_perm: string) => true);
      const route = createRouteSnapshot({ permission: 'INVENTARIO_CONSULTAR' });

      const result = TestBed.runInInjectionContext(() => permissionGuard(route, mockState));

      expect(result).toBe(true);
    });
  });

  describe('planModuleGuard', () => {
    it('sin requiredModule => permite el acceso por defecto', () => {
      const route = createRouteSnapshot({});
      const result = TestBed.runInInjectionContext(() => planModuleGuard(route, mockState));
      expect(result).toBe(true);
    });

    it('con módulo contratado en el plan => permite el acceso (retorna true)', () => {
      mockAuthService.hasModule.mockReturnValue(true);
      const route = {
        data: { requiredModule: 'MOTOR_MRP' },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => planModuleGuard(route, mockState));
      expect(result).toBe(true);
      expect(router.navigate).not.toHaveBeenCalled();
    });

    it('con módulo NO contratado en el plan => bloquea, redirige a /administracion/suscripcion y retorna false', () => {
      mockAuthService.hasModule.mockReturnValue(false);
      const route = {
        data: { requiredModule: 'MOTOR_MRP' },
      } as unknown as ActivatedRouteSnapshot;

      const result = TestBed.runInInjectionContext(() => planModuleGuard(route, mockState));
      expect(result).toBe(false);
      expect(router.navigate).toHaveBeenCalledWith(['/administracion/suscripcion'], {
        queryParams: { moduloBloqueado: 'MOTOR_MRP' },
      });
    });
  });
});
