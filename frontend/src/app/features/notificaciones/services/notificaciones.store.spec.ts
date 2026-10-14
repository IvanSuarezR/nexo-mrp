import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Notificacion } from '../models/notificacion.model';
import { NotificacionesService } from './notificaciones.service';
import { NotificacionesStore } from './notificaciones.store';

describe('NotificacionesStore', () => {
  let store: NotificacionesStore;
  let service: {
    resumen: ReturnType<typeof vi.fn>;
    listar: ReturnType<typeof vi.fn>;
    marcarLeida: ReturnType<typeof vi.fn>;
    marcarTodasLeidas: ReturnType<typeof vi.fn>;
  };

  const alerta: Notificacion = {
    id: 42,
    tipo: 'STOCK_BAJO',
    severidad: 'CRITICA',
    titulo: 'Stock bajo: MAT-01',
    detalle: 'Quedan 2 unidades.',
    articuloId: 1,
    articuloCodigo: 'MAT-01',
    origen: 'INVENTARIO',
    referenciaEvento: 'MOVIMIENTO_INVENTARIO:42',
    rutaDestino: '/articulos?articuloId=1',
    leida: false,
    creadaEn: '2026-10-14T10:00:00Z',
    leidaEn: null,
  };

  beforeEach(() => {
    service = {
      resumen: vi.fn().mockReturnValue(of({ noLeidas: 1 })),
      listar: vi.fn().mockReturnValue(of([alerta])),
      marcarLeida: vi.fn().mockReturnValue(of({ ...alerta, leida: true, leidaEn: '2026-10-14T10:01:00Z' })),
      marcarTodasLeidas: vi.fn().mockReturnValue(of({ noLeidas: 0 })),
    };
    TestBed.configureTestingModule({
      providers: [{ provide: NotificacionesService, useValue: service }],
    });
    store = TestBed.inject(NotificacionesStore);
  });

  it('carga alertas y actualiza el contador', () => {
    store.cargar({ soloNoLeidas: true });
    expect(service.listar).toHaveBeenCalledWith({ soloNoLeidas: true });
    expect(store.notificaciones()).toEqual([alerta]);
    expect(store.noLeidas()).toBe(1);
  });

  it('marca una alerta leída y reduce el contador inmediatamente', () => {
    store.cargar();
    store.marcarLeida(alerta);
    expect(store.notificaciones()[0].leida).toBe(true);
    expect(store.noLeidas()).toBe(0);
  });

  it('marca todas las alertas como leídas', () => {
    store.cargar();
    store.marcarTodasLeidas();
    expect(store.notificaciones().every((item) => item.leida)).toBe(true);
    expect(store.noLeidas()).toBe(0);
  });
});
