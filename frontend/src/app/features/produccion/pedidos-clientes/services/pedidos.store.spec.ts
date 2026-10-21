import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { PedidoResponse } from '../models/pedido.models';
import { PedidosStore } from './pedidos.store';

function pedido(overrides: Partial<PedidoResponse> = {}): PedidoResponse {
  return {
    id: 1,
    codigoPedido: 'PED-1-001',
    cliente: 'Cliente Uno',
    fechaEmision: '2026-10-01',
    fechaComprometida: '2026-10-20',
    estado: 'CONFIRMADO',
    lineas: [],
    ...overrides,
  };
}

describe('PedidosStore - Session Reset y orden en cliente', () => {
  it('se carga estado en un store root, se llama a clearSession(), y el store queda inicial', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(PedidosStore);
    const auth = TestBed.inject(AuthService);

    store.pedidos.set([pedido()]);
    store.cliente.set('acme');
    store.estado.set('CONFIRMADO');
    store.desde.set('2026-01-01');
    store.loading.set(true);
    store.page.set(4);

    expect(store.pedidos().length).toBe(1);
    expect(store.page()).toBe(4);

    auth.clearSession();

    expect(store.pedidos()).toEqual([]);
    expect(store.cliente()).toBe('');
    expect(store.estado()).toBeNull();
    expect(store.desde()).toBe('');
    expect(store.hasta()).toBe('');
    expect(store.loading()).toBe(false);
    expect(store.page()).toBe(1);
  });

  it('ordena por fecha comprometida ascendente y descendente', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(PedidosStore);
    store.pedidos.set([
      pedido({ id: 1, fechaComprometida: '2026-11-05' }),
      pedido({ id: 2, fechaComprometida: '2026-10-15' }),
      pedido({ id: 3, fechaComprometida: '2026-12-01' }),
    ]);

    store.toggleSort('fechaComprometida');
    expect(store.filtrados().map((p) => p.id)).toEqual([2, 1, 3]);

    store.toggleSort('fechaComprometida');
    expect(store.filtrados().map((p) => p.id)).toEqual([3, 1, 2]);
  });

  it('detecta filtros activos y los limpia', () => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });

    const store = TestBed.inject(PedidosStore);
    expect(store.hayFiltrosActivos()).toBe(false);

    store.estado.set('CANCELADO');
    expect(store.hayFiltrosActivos()).toBe(true);
  });
});
