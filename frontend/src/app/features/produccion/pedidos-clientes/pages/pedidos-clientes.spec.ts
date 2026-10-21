import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';
import { PedidoResponse } from '../models/pedido.models';
import { PedidosService } from '../services/pedidos.service';
import { PedidosStore } from '../services/pedidos.store';
import { PedidosClientesPage } from './pedidos-clientes';

const mockPedido: PedidoResponse = {
  id: 1,
  codigoPedido: 'PED-1-001',
  cliente: 'Comercial Andina',
  fechaEmision: '2026-10-01',
  fechaComprometida: '2026-10-20',
  estado: 'CONFIRMADO',
  lineas: [
    {
      id: 10,
      idArticulo: 5,
      codigoArticulo: 'PT-001',
      descripcionArticulo: 'Mesa plegable',
      unidadMedida: 'un',
      cantidad: 100,
    },
  ],
};

function seedSession(roles: string[], permisos: string[]): void {
  const b64 = (o: object) =>
    btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  sessionStorage.setItem(TOKEN_KEY, `${b64({ alg: 'HS256' })}.${b64({ roles, permisos })}.sig`);
  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({ id: '1', fullName: 'Test User', email: 'test@example.com', roles }),
  );
}

describe('PedidosClientesPage - Catálogo y Permisos (HU-16)', () => {
  let pedidosServiceMock: Partial<PedidosService>;
  let confirmationServiceMock: ConfirmationService;
  let messageServiceMock: MessageService;

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: PedidosService, useValue: pedidosServiceMock },
        { provide: ConfirmationService, useValue: confirmationServiceMock },
        { provide: MessageService, useValue: messageServiceMock },
        PedidosStore,
      ],
    });
    const fixture = TestBed.createComponent(PedidosClientesPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    sessionStorage.clear();
    pedidosServiceMock = {
      getPedidos: vi.fn().mockReturnValue(of([mockPedido])),
      getPedidoById: vi.fn().mockReturnValue(of(mockPedido)),
      crearPedido: vi.fn().mockReturnValue(of(mockPedido)),
      actualizarPedido: vi.fn().mockReturnValue(of(mockPedido)),
      cancelarPedido: vi.fn().mockReturnValue(of(void 0)),
      getArticulos: vi.fn().mockReturnValue(of([])),
    };
    confirmationServiceMock = {
      confirm: vi.fn().mockImplementation((options: { accept?: () => void }) => {
        options.accept?.();
        return confirmationServiceMock;
      }),
      close: vi.fn(),
    } as unknown as ConfirmationService;
    messageServiceMock = {
      add: vi.fn(),
      clear: vi.fn(),
    } as unknown as MessageService;
  });

  it('sin permisos de creación/edición/cancelación oculta las acciones protegidas', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).not.toContain('Nuevo pedido');
    expect(el.querySelector('button[aria-label="Editar pedido"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Cancelar pedido"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Ver detalle del pedido"]')).not.toBeNull();
  });

  it('con PEDIDOS_CREAR muestra el botón "Nuevo pedido"', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR', 'PEDIDOS_CREAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo pedido');
  });

  it('con PEDIDOS_EDITAR muestra el botón editar en la tabla', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR', 'PEDIDOS_EDITAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Editar pedido"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Cancelar pedido"]')).toBeNull();
  });

  it('con PEDIDOS_CANCELAR muestra el botón cancelar en la tabla', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR', 'PEDIDOS_CANCELAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Cancelar pedido"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Editar pedido"]')).toBeNull();
  });

  it('un pedido CANCELADO no ofrece editar ni cancelar', () => {
    pedidosServiceMock.getPedidos = vi
      .fn()
      .mockReturnValue(of([{ ...mockPedido, estado: 'CANCELADO' as const }]));
    const fixture = render(['ADMINISTRADOR'], []);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Editar pedido"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Cancelar pedido"]')).toBeNull();
  });

  it('cancelar un pedido dispara el servicio y marca el estado localmente', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['PEDIDOS_CONSULTAR', 'PEDIDOS_CANCELAR']);
    const comp = fixture.componentInstance;

    comp.cancelar(mockPedido);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(pedidosServiceMock.cancelarPedido).toHaveBeenCalledWith(1);
    expect(comp.store.pedidos()[0].estado).toBe('CANCELADO');
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Pedido cancelado' }),
    );
  });

  it('limpiar filtros restablece búsqueda, estado y fechas', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.onEstadoChange('CONFIRMADO');
    comp.onDesdeChange('2026-10-01');
    expect(comp.store.estado()).toBe('CONFIRMADO');
    expect(comp.store.desde()).toBe('2026-10-01');

    comp.limpiarFiltros();
    expect(comp.store.estado()).toBeNull();
    expect(comp.store.desde()).toBe('');
    expect(comp.store.hasta()).toBe('');
    expect(comp.searchTerm()).toBe('');
  });
});
