import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';
import { MpsResponse } from '../models/mps.models';
import { MpsService } from '../services/mps.service';
import { MpsStore } from '../services/mps.store';
import { MpsPage } from './mps';

const mockFila: MpsResponse = {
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

describe('MpsPage - Grilla y Permisos (HU-17)', () => {
  let mpsServiceMock: Partial<MpsService>;
  let confirmationServiceMock: ConfirmationService;
  let messageServiceMock: MessageService;

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: MpsService, useValue: mpsServiceMock },
        { provide: ConfirmationService, useValue: confirmationServiceMock },
        { provide: MessageService, useValue: messageServiceMock },
        MpsStore,
      ],
    });
    const fixture = TestBed.createComponent(MpsPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    sessionStorage.clear();
    mpsServiceMock = {
      getMps: vi.fn().mockReturnValue(of([mockFila])),
      getMpsById: vi.fn().mockReturnValue(of(mockFila)),
      crearMps: vi.fn().mockReturnValue(of(mockFila)),
      actualizarMps: vi.fn().mockReturnValue(of(mockFila)),
      eliminarMps: vi.fn().mockReturnValue(of(void 0)),
      consolidar: vi.fn().mockReturnValue(of({ filas: 1, mps: [mockFila] })),
      getAtp: vi.fn().mockReturnValue(
        of({
          idArticulo: 5,
          codigoArticulo: 'PT-001',
          descripcionArticulo: 'Mesa plegable',
          unidadMedida: 'un',
          stockInicial: 0,
          periodos: [],
        }),
      ),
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

  it('sin permisos de creación/edición/eliminación oculta las acciones protegidas', () => {
    const fixture = render(['PLANIFICADOR'], ['MPS_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).not.toContain('Nuevo período');
    expect(el.textContent).not.toContain('Consolidar pedidos firmes');
    expect(el.querySelector('button[aria-label="Editar período del MPS"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Eliminar período del MPS"]')).toBeNull();
  });

  it('con MPS_CREAR muestra el botón "Nuevo período"', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['MPS_CONSULTAR', 'MPS_CREAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo período');
  });

  it('con MPS_EDITAR muestra consolidar y editar, pero no eliminar', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['MPS_CONSULTAR', 'MPS_EDITAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Consolidar pedidos firmes');
    expect(el.querySelector('button[aria-label="Editar período del MPS"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Eliminar período del MPS"]')).toBeNull();
  });

  it('con MPS_ELIMINAR muestra el botón eliminar de la fila', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['MPS_CONSULTAR', 'MPS_ELIMINAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Eliminar período del MPS"]')).not.toBeNull();
  });

  it('eliminar un período dispara el servicio y lo quita del store', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.eliminar(mockFila);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(mpsServiceMock.eliminarMps).toHaveBeenCalledWith(1);
    expect(comp.store.filas()).toEqual([]);
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Período eliminado' }),
    );
  });

  it('consolidar pedidos firmes reemplaza la grilla y avisa las filas afectadas', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['MPS_CONSULTAR', 'MPS_EDITAR']);
    const comp = fixture.componentInstance;

    comp.onConsolidar({ desde: null, hasta: null });

    expect(mpsServiceMock.consolidar).toHaveBeenCalledWith({ desde: null, hasta: null });
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Consolidación completada' }),
    );
    expect(comp.consolidando()).toBe(false);
  });

  it('abre en la pestaña MPS y puede cambiar a la vista ATP (HU-18)', () => {
    const fixture = render(['JEFE_PRODUCCION'], ['MPS_CONSULTAR']);
    const comp = fixture.componentInstance;
    const el = fixture.nativeElement as HTMLElement;

    expect(comp.tabActivo()).toBe('mps');
    expect(el.querySelector('app-atp-vista')).toBeNull();

    comp.cambiarTab('atp');
    fixture.detectChanges();

    expect(comp.tabActivo()).toBe('atp');
    expect(el.querySelector('app-atp-vista')).not.toBeNull();
  });
});
