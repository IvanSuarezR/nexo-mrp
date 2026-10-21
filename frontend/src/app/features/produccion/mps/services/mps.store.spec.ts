import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { MpsResponse } from '../models/mps.models';
import { MpsStore } from './mps.store';

function fila(overrides: Partial<MpsResponse> = {}): MpsResponse {
  return {
    id: 1,
    idArticulo: 5,
    codigoArticulo: 'PT-001',
    descripcionArticulo: 'Mesa plegable',
    unidadMedida: 'un',
    anio: 2026,
    semanaPeriodo: 10,
    cantidadPronosticada: 100,
    cantidadPedidosFirmes: 80,
    cantidadMpsFinal: 100,
    disponibleParaPrometer: 20,
    ...overrides,
  };
}

describe('MpsStore - Session Reset y filtros', () => {
  it('se carga estado en un store root, se llama a clearSession(), y el store queda inicial', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(MpsStore);
    const auth = TestBed.inject(AuthService);

    store.filas.set([fila()]);
    store.idArticulo.set(5);
    store.anio.set(2026);
    store.semanaDesde.set(10);
    store.loading.set(true);

    expect(store.filas().length).toBe(1);
    expect(store.anio()).toBe(2026);

    auth.clearSession();

    expect(store.filas()).toEqual([]);
    expect(store.idArticulo()).toBeNull();
    expect(store.anio()).toBeNull();
    expect(store.semanaDesde()).toBeNull();
    expect(store.semanaHasta()).toBeNull();
    expect(store.loading()).toBe(false);
    expect(store.error()).toBeNull();
  });

  it('detecta filtros activos', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(MpsStore);
    expect(store.hayFiltrosActivos()).toBe(false);

    store.semanaDesde.set(1);
    expect(store.hayFiltrosActivos()).toBe(true);
  });

  it('actualiza y elimina filas localmente', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(MpsStore);
    store.reemplazar([fila({ id: 1 }), fila({ id: 2 })]);

    store.actualizarLocal(fila({ id: 2, cantidadMpsFinal: 150 }));
    expect(store.filas().find((f) => f.id === 2)?.cantidadMpsFinal).toBe(150);

    store.eliminarLocal(1);
    expect(store.filas().map((f) => f.id)).toEqual([2]);
  });
});
