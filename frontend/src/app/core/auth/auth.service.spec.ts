import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { HasPermissionDirective } from '@shared/directives/has-permission.directive';
import { AuthService, TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';

function fakeJwt(claims: object): string {
  const b64 = (o: object) => btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${b64({ alg: 'HS256' })}.${b64(claims)}.sig`;
}

function seedSession(roles: string[], permisos: string[]): void {
  sessionStorage.setItem(TOKEN_KEY, fakeJwt({ roles, permisos }));
  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({ id: '1', fullName: 'Test User', email: 't@t.com', roles }),
  );
}

@Component({
  standalone: true,
  imports: [HasPermissionDirective],
  template: `<button id="crear" *appHasPermission="'ARTICULOS_CREAR'">Crear</button>`,
})
class HostComponent {}

describe('AuthService.hasPermission', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });
  });

  it('retorna false sin usuario autenticado', () => {
    expect(TestBed.inject(AuthService).hasPermission('ARTICULOS_CREAR')).toBe(false);
  });

  it('retorna true si el JWT contiene el permiso', () => {
    seedSession(['PLANIFICADOR'], ['ARTICULOS_CREAR']);
    const auth = TestBed.inject(AuthService);
    expect(auth.hasPermission('ARTICULOS_CREAR')).toBe(true);
    expect(auth.hasPermission('ARTICULOS_EDITAR')).toBe(false);
  });

  it('ADMINISTRADOR siempre tiene permiso', () => {
    seedSession(['ADMINISTRADOR'], []);
    expect(TestBed.inject(AuthService).hasPermission('BOM_CREAR')).toBe(true);
  });

  it('no altera hasAnyRole', () => {
    seedSession(['PLANIFICADOR'], []);
    const auth = TestBed.inject(AuthService);
    expect(auth.hasAnyRole(['PLANIFICADOR'])).toBe(true);
    expect(auth.hasAnyRole(['COMPRADOR'])).toBe(false);
  });
});

describe('appHasPermission', () => {
  beforeEach(() => sessionStorage.clear());

  function render(roles: string[], permisos: string[]): HTMLElement {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('muestra el elemento con permiso', () => {
    expect(render(['PLANIFICADOR'], ['ARTICULOS_CREAR']).querySelector('#crear')).not.toBeNull();
  });

  it('oculta el elemento sin permiso', () => {
    expect(render(['PLANIFICADOR'], []).querySelector('#crear')).toBeNull();
  });

  it('muestra el elemento a ADMINISTRADOR', () => {
    expect(render(['ADMINISTRADOR'], []).querySelector('#crear')).not.toBeNull();
  });
});

describe('AuthService.syncPlanModules', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  function seedModules(modulos: string[]): void {
    sessionStorage.setItem(TOKEN_KEY, fakeJwt({ roles: ['ADMINISTRADOR'], permisos: [], modulos }));
    sessionStorage.setItem(
      USER_KEY,
      JSON.stringify({ id: '1', fullName: 'Ana Admin', email: 'a@a.com', roles: ['ADMINISTRADOR'] }),
    );
  }

  function prepare(modulos: string[]): void {
    sessionStorage.clear();
    seedModules(modulos);
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    http.match(() => true).forEach((pendiente) => pendiente.flush({}));
  }

  it('renueva la sesión cuando el plan trae módulos nuevos', () => {
    prepare(['CATALOGO']);
    let cambio: boolean | undefined;
    auth.syncPlanModules().subscribe((valor) => (cambio = valor));

    http.expectOne((r) => r.url.endsWith('/api/saas/mis-modulos')).flush(['CATALOGO', 'RESPALDOS']);
    const nuevoToken = fakeJwt({ roles: ['ADMINISTRADOR'], permisos: [], modulos: ['CATALOGO', 'RESPALDOS'] });
    http.expectOne((r) => r.url.endsWith('/api/auth/refresh') && r.method === 'POST').flush({
      accessToken: nuevoToken,
      tokenType: 'Bearer',
      expiresAt: '2099-01-01T00:00:00Z',
      user: { id: 1, fullName: 'Ana Admin', email: 'a@a.com', roles: ['ADMINISTRADOR'] },
    });

    expect(cambio).toBe(true);
    expect(auth.userModules()).toEqual(['CATALOGO', 'RESPALDOS']);
    expect(sessionStorage.getItem(TOKEN_KEY)).toBe(nuevoToken);
  });

  it('no renueva la sesión si los módulos no cambiaron', () => {
    prepare(['CATALOGO', 'INVENTARIOS']);
    let cambio: boolean | undefined;
    auth.syncPlanModules().subscribe((valor) => (cambio = valor));

    http.expectOne((r) => r.url.endsWith('/api/saas/mis-modulos')).flush(['INVENTARIOS', 'CATALOGO']);
    http.expectNone((r) => r.url.endsWith('/api/auth/refresh'));
    expect(cambio).toBe(false);
  });
});

describe('AuthService: Recordarme', () => {
  const respuesta = (token: string) => ({
    accessToken: token,
    tokenType: 'Bearer',
    expiresAt: '2099-01-01T00:00:00Z',
    user: { id: 1, fullName: 'Ana Admin', email: 'a@a.com', roles: ['ADMINISTRADOR'] },
  });

  function preparar(): { auth: AuthService; http: HttpTestingController } {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    const auth = TestBed.inject(AuthService);
    const http = TestBed.inject(HttpTestingController);
    http.match(() => true).forEach((pendiente) => pendiente.flush({}));
    return { auth, http };
  }

  function ingresar(recordar: boolean, token: string): AuthService {
    const { auth, http } = preparar();
    auth.login('a@a.com', 'Password123!', recordar).subscribe();
    http.expectOne((r) => r.url.endsWith('/api/auth/login')).flush(respuesta(token));
    return auth;
  }

  beforeEach(() => {
    sessionStorage.clear();
    localStorage.clear();
  });

  it('sin marcar, la sesión queda solo en esta pestaña', () => {
    const token = fakeJwt({ roles: ['ADMINISTRADOR'] });
    ingresar(false, token);
    expect(sessionStorage.getItem(TOKEN_KEY)).toBe(token);
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
  });

  it('marcado, la sesión sigue al volver a abrir el navegador', () => {
    const token = fakeJwt({ roles: ['ADMINISTRADOR'] });
    ingresar(true, token);
    expect(localStorage.getItem(TOKEN_KEY)).toBe(token);
    expect(sessionStorage.getItem(TOKEN_KEY)).toBeNull();

    // Navegador nuevo: la pestaña empieza sin sessionStorage y el servicio se crea otra vez.
    sessionStorage.clear();
    TestBed.resetTestingModule();
    expect(preparar().auth.token()).toBe(token);
  });

  it('cerrar sesión borra la sesión recordada', () => {
    const auth = ingresar(true, fakeJwt({ roles: ['ADMINISTRADOR'] }));
    auth.clearSession();
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(USER_KEY)).toBeNull();
    expect(auth.token()).toBeNull();
  });

  it('un ingreso sin marcar reemplaza la sesión recordada anterior', () => {
    ingresar(true, fakeJwt({ roles: ['ADMINISTRADOR'], n: 1 }));
    TestBed.resetTestingModule();
    const nuevo = fakeJwt({ roles: ['ADMINISTRADOR'], n: 2 });
    ingresar(false, nuevo);
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
    expect(sessionStorage.getItem(TOKEN_KEY)).toBe(nuevo);
  });
});
