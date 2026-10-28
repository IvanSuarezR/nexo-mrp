import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { Permissions } from '@core/permissions/permission.constants';
import { SaldosInventarioService } from '../../../inventario/saldos/services/saldos-inventario.service';
import { MpsService } from '../../mps/services/mps.service';
import { SolicitudMaterial } from '../models/solicitud-material.models';
import { SolicitudesMaterialesService } from '../services/solicitudes-materiales.service';
import { SolicitudesMaterialesPage } from './solicitudes-materiales';

const solicitud: SolicitudMaterial = {
  id: 8,
  idArticuloFabricar: 20,
  codigoArticuloFabricar: 'PT-20',
  descripcionArticuloFabricar: 'Producto terminado',
  cantidadPlanificada: 5,
  idOrdenPlanificada: null,
  estado: 'PENDIENTE',
  creadaEn: '2026-01-01T10:00:00Z',
  detalles: [{
    id: 81,
    idArticulo: 30,
    codigoArticulo: 'MP-30',
    descripcionArticulo: 'Materia prima',
    unidadMedida: 'kg',
    cantidadSolicitada: 10,
    cantidadEntregada: 0,
    cantidadPendiente: 10,
  }],
};

describe('SolicitudesMaterialesPage', () => {
  let solicitudesService: {
    listar: ReturnType<typeof vi.fn>;
    pendientes: ReturnType<typeof vi.fn>;
    obtener: ReturnType<typeof vi.fn>;
    entregas: ReturnType<typeof vi.fn>;
    crear: ReturnType<typeof vi.fn>;
    entregar: ReturnType<typeof vi.fn>;
  };
  let mpsService: { getArticulos: ReturnType<typeof vi.fn> };
  let inventarioService: { getAlmacenes: ReturnType<typeof vi.fn> };
  let authService: { hasPermission: ReturnType<typeof vi.fn> };

  function render(canCrear: boolean, canEntregar: boolean) {
    authService.hasPermission.mockImplementation((permission: string) =>
      permission === Permissions.MRP_EJECUTAR ? canCrear
        : permission === Permissions.INVENTARIO_CREAR ? canEntregar
          : permission === Permissions.INVENTARIO_CONSULTAR,
    );
    TestBed.configureTestingModule({
      imports: [SolicitudesMaterialesPage],
      providers: [
        { provide: SolicitudesMaterialesService, useValue: solicitudesService },
        { provide: MpsService, useValue: mpsService },
        { provide: SaldosInventarioService, useValue: inventarioService },
        { provide: AuthService, useValue: authService },
        { provide: MessageService, useValue: { add: vi.fn() } },
      ],
    });
    const fixture = TestBed.createComponent(SolicitudesMaterialesPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    solicitudesService = {
      listar: vi.fn().mockReturnValue(of({
        content: [solicitud], totalPages: 1, totalElements: 1, number: 0, size: 20,
        first: true, last: true,
      })),
      pendientes: vi.fn().mockReturnValue(of({
        content: [solicitud], totalPages: 1, totalElements: 1, number: 0, size: 20,
        first: true, last: true,
      })),
      obtener: vi.fn().mockReturnValue(of(solicitud)),
      entregas: vi.fn().mockReturnValue(of([])),
      crear: vi.fn().mockReturnValue(of(solicitud)),
      entregar: vi.fn().mockReturnValue(of({
        id: 9, idSolicitud: solicitud.id, idAlmacen: 7, nombreAlmacen: 'Almacén',
        idUsuario: 1, emailUsuario: 'almacen@example.com', claveIdempotencia: 'key-1',
        entregadaEn: '2026-01-01T10:00:00Z', detalles: [],
      })),
    };
    mpsService = { getArticulos: vi.fn().mockReturnValue(of([])) };
    inventarioService = {
      getAlmacenes: vi.fn().mockReturnValue(of([{ id: 7, nombre: 'Almacén autorizado' }])),
    };
    authService = { hasPermission: vi.fn() };
  });

  it('carga solicitudes generales para PLANIFICADOR y pendientes para ALMACENERO', () => {
    render(true, false);
    expect(solicitudesService.listar).toHaveBeenCalledOnce();
    expect(solicitudesService.pendientes).not.toHaveBeenCalled();

    TestBed.resetTestingModule();
    solicitudesService.listar.mockClear();
    solicitudesService.pendientes.mockClear();
    render(false, true);
    expect(solicitudesService.pendientes).toHaveBeenCalledOnce();
    expect(solicitudesService.listar).not.toHaveBeenCalled();
  });

  it('reintenta una entrega fallida con la misma clave idempotente y datos actualizados', () => {
    solicitudesService.entregar
      .mockReturnValueOnce(throwError(() => ({ error: { message: 'Stock insuficiente' } })))
      .mockReturnValueOnce(of({
        id: 9, idSolicitud: solicitud.id, idAlmacen: 7, nombreAlmacen: 'Almacén',
        idUsuario: 1, emailUsuario: 'almacen@example.com', claveIdempotencia: 'key-1',
        entregadaEn: '2026-01-01T10:00:00Z', detalles: [],
      }));
    const fixture = render(false, true);
    const page = fixture.componentInstance;

    page.seleccionarSolicitud(solicitud);
    page.actualizarCantidad(81, 4);
    page.confirmarEntrega();
    const clave = solicitudesService.entregar.mock.calls[0][1].claveIdempotencia;

    page.actualizarCantidad(81, 3);
    page.confirmarEntrega();

    expect(solicitudesService.entregar).toHaveBeenCalledTimes(2);
    expect(solicitudesService.entregar.mock.calls[1][1]).toEqual({
      idAlmacen: 7,
      claveIdempotencia: clave,
      detalles: [{ idDetalle: 81, cantidad: 3 }],
    });
  });
});
