import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, RouterStateSnapshot, UrlTree } from '@angular/router';
import { describe, expect, it } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { nivelGuard } from './nivel.guard';

function evaluar(esSuperAdmin: boolean, url: string): boolean | UrlTree {
  TestBed.resetTestingModule();
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      {
        provide: AuthService,
        useValue: {
          esSuperAdmin: () => esSuperAdmin,
          inicio: () => (esSuperAdmin ? '/saas-admin/tenants' : '/dashboard'),
        },
      },
    ],
  });
  return TestBed.runInInjectionContext(() =>
    nivelGuard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
  ) as boolean | UrlTree;
}

describe('nivelGuard', () => {
  it('deja pasar a los usuarios de empresa a cualquier módulo', () => {
    expect(evaluar(false, '/articulos')).toBe(true);
  });

  it('el Super Admin entra a la consola de plataforma y a las cuentas de plataforma', () => {
    expect(evaluar(true, '/saas-admin/tenants')).toBe(true);
    expect(evaluar(true, '/users')).toBe(true);
  });

  it('el Super Admin no abre módulos operativos: vuelve a su consola', () => {
    const resultado = evaluar(true, '/mrp/ejecucion');
    expect(resultado instanceof UrlTree).toBe(true);
    expect((resultado as UrlTree).toString()).toBe('/saas-admin/tenants');
  });
});
