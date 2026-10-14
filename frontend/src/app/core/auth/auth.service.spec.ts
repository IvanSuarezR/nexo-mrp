import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { beforeEach, describe, expect, it } from 'vitest';
import { HasPermissionDirective } from '@shared/directives/has-permission.directive';
import { AuthService } from '@core/auth/auth.service';

function fakeJwt(claims: object): string {
  const b64 = (o: object) => btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${b64({ alg: 'HS256' })}.${b64(claims)}.sig`;
}

function seedSession(roles: string[], permisos: string[]): void {
  sessionStorage.setItem('nexomrp.accessToken', fakeJwt({ roles, permisos }));
  sessionStorage.setItem(
    'nexomrp.currentUser',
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
