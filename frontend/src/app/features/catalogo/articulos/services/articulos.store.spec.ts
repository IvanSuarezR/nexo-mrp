import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { ArticulosStore } from './articulos.store';
import { AuthService } from '@core/auth/auth.service';
import { ArticuloResponse } from '@shared/models/articulo.models';

describe('ArticulosStore - Session Reset al cerrar sesión', () => {
  it('se carga estado en un store root, se llama a clearSession(), y el store queda en su estado inicial', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient()],
    });

    const store = TestBed.inject(ArticulosStore);
    const auth = TestBed.inject(AuthService);

    // 1. Cargar estado en el store root
    const dummyArticulo: ArticuloResponse = {
      id: 99,
      idUnidad: 1,
      nombreUnidad: 'Unidad',
      simboloUnidad: 'u',
      codigo: 'ART-99',
      descripcion: 'Artículo de prueba',
      tipo: 'PRODUCTO_TERMINADO',
      origen: 'FABRICADO',
      leadTime: 5,
      clasificacionAbc: 'A',
      lowLevelCode: 0,
      activo: true,
      consumoAnual: 100,
      abcManual: false,
      creadoEn: '2026-01-01T00:00:00Z',
    };
    store.articulos.set([dummyArticulo]);
    store.q.set('filtro-activo');
    store.loading.set(true);
    store.page.set(3);

    expect(store.articulos().length).toBe(1);
    expect(store.q()).toBe('filtro-activo');
    expect(store.loading()).toBe(true);
    expect(store.page()).toBe(3);

    // 2. Invocar clearSession() en AuthService
    auth.clearSession();

    // 3. Verificar que el store root quedó en su estado inicial
    expect(store.articulos()).toEqual([]);
    expect(store.q()).toBe('');
    expect(store.loading()).toBe(false);
    expect(store.page()).toBe(1);
    expect(store.error()).toBeNull();
  });
});
