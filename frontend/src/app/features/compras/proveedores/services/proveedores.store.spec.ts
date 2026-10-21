import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { ProveedorResponse } from '../models/proveedor.models';
import { ProveedoresStore } from './proveedores.store';

describe('ProveedoresStore - Session Reset al cerrar sesión', () => {
  it('se carga estado en el store root, se llama a clearSession(), y el store queda en su estado inicial', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient()],
    });

    const store = TestBed.inject(ProveedoresStore);
    const auth = TestBed.inject(AuthService);

    const dummyProveedor: ProveedorResponse = {
      id: 7,
      razonSocial: 'Acero Boliviano S.A.',
      contacto: 'Juan Pérez',
      telefono: '700-00000',
      email: 'ventas@acerobo.example',
      leadTimeDias: 5,
      activo: true,
    };
    store.proveedores.set([dummyProveedor]);
    store.q.set('acero');
    store.estado.set('ACTIVOS');
    store.loading.set(true);
    store.page.set(3);

    expect(store.proveedores().length).toBe(1);
    expect(store.q()).toBe('acero');
    expect(store.page()).toBe(3);

    auth.clearSession();

    expect(store.proveedores()).toEqual([]);
    expect(store.q()).toBe('');
    expect(store.estado()).toBe('TODOS');
    expect(store.loading()).toBe(false);
    expect(store.error()).toBeNull();
    expect(store.page()).toBe(1);
  });

  it('filtra por estado y ordena por razón social en cliente', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient()],
    });

    const store = TestBed.inject(ProveedoresStore);
    const base: ProveedorResponse = {
      id: 1,
      razonSocial: '',
      contacto: null,
      telefono: null,
      email: null,
      leadTimeDias: null,
      activo: true,
    };

    store.proveedores.set([
      { ...base, id: 1, razonSocial: 'Zeta', activo: true },
      { ...base, id: 2, razonSocial: 'Alfa', activo: false },
    ]);

    store.estado.set('ACTIVOS');
    expect(store.filtrados().map((p) => p.id)).toEqual([1]);

    store.estado.set('TODOS');
    store.toggleSort('razonSocial');
    expect(store.filtrados().map((p) => p.razonSocial)).toEqual(['Alfa', 'Zeta']);
  });
});
