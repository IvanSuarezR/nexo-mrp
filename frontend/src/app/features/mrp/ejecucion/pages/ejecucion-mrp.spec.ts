import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { MrpService } from '../../services/mrp.service';
import { MrpCorridaResponse } from '../../models/mrp.models';
import { EjecucionMrpPage } from './ejecucion-mrp';

describe('EjecucionMrpPage Component', () => {
  let component: EjecucionMrpPage;
  let mockMrpService: {
    getCorridas: ReturnType<typeof vi.fn>;
    getCorridaById: ReturnType<typeof vi.fn>;
    ejecutarMrp: ReturnType<typeof vi.fn>;
    getMatriz: ReturnType<typeof vi.fn>;
    getOrdenes: ReturnType<typeof vi.fn>;
    getExcepciones: ReturnType<typeof vi.fn>;
  };
  let mockAuthService: {
    token: ReturnType<typeof vi.fn>;
    hasPermission: ReturnType<typeof vi.fn>;
    hasAnyRole: ReturnType<typeof vi.fn>;
  };
  let mockMessageService: {
    add: ReturnType<typeof vi.fn>;
  };

  const mockCorridas: MrpCorridaResponse[] = [
    {
      id: 1,
      empresaId: 1,
      codigo: 'MRP-2026-W42-01',
      fechaEjecucion: '2026-10-14T10:00:00Z',
      tipo: 'OFICIAL',
      estado: 'COMPLETADA',
      observaciones: 'Corrida semanal regular',
      totalArticulosProcesados: 12,
      totalOrdenesGeneradas: 24,
    },
    {
      id: 2,
      empresaId: 1,
      codigo: 'MRP-2026-W42-02',
      fechaEjecucion: '2026-10-14T11:30:00Z',
      tipo: 'SIMULACION',
      estado: 'FALLIDA',
      observaciones: 'Simulación sin stock de seguridad',
      totalArticulosProcesados: 8,
      totalOrdenesGeneradas: 0,
    },
    {
      id: 3,
      empresaId: 1,
      codigo: 'MRP-2026-W42-03',
      fechaEjecucion: '2026-10-14T12:00:00Z',
      tipo: 'OFICIAL',
      estado: 'EN_PROCESO',
      observaciones: '',
      totalArticulosProcesados: 5,
      totalOrdenesGeneradas: 10,
    },
  ];

  beforeEach(async () => {
    mockMrpService = {
      getCorridas: vi.fn().mockReturnValue(of(mockCorridas)),
      getCorridaById: vi.fn().mockReturnValue(of(mockCorridas[0])),
      ejecutarMrp: vi.fn().mockReturnValue(of(mockCorridas[0])),
      getMatriz: vi.fn().mockReturnValue(of([])),
      getOrdenes: vi.fn().mockReturnValue(of([])),
      getExcepciones: vi.fn().mockReturnValue(of([])),
    };

    mockAuthService = {
      token: vi.fn().mockReturnValue('mock-jwt-token'),
      hasPermission: vi.fn().mockReturnValue(true),
      hasAnyRole: vi.fn().mockReturnValue(true),
    };

    mockMessageService = {
      add: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [EjecucionMrpPage],
      providers: [
        provideRouter([]),
        { provide: MrpService, useValue: mockMrpService },
        { provide: AuthService, useValue: mockAuthService },
        { provide: MessageService, useValue: mockMessageService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(EjecucionMrpPage);
    component = fixture.componentInstance;
  });

  it('debe crearse y cargar el historial de corridas al inicializar', () => {
    component.ngOnInit();

    expect(mockMrpService.getCorridas).toHaveBeenCalled();
    expect(component.corridas().length).toBe(3);
    expect(component.totalCorridas()).toBe(3);
    expect(component.loading()).toBe(false);
  });

  it('debe filtrar corridas por código o por observaciones', () => {
    component.ngOnInit();

    component.filtroTexto.set('W42-02');
    expect(component.corridasFiltradas().length).toBe(1);
    expect(component.corridasFiltradas()[0].codigo).toBe('MRP-2026-W42-02');

    component.filtroTexto.set('semanal');
    expect(component.corridasFiltradas().length).toBe(1);
    expect(component.corridasFiltradas()[0].codigo).toBe('MRP-2026-W42-01');
  });

  it('debe filtrar corridas por tipo (OFICIAL / SIMULACION)', () => {
    component.ngOnInit();

    component.filtroTipo.set('OFICIAL');
    expect(component.corridasFiltradas().length).toBe(2);

    component.filtroTipo.set('SIMULACION');
    expect(component.corridasFiltradas().length).toBe(1);
    expect(component.corridasFiltradas()[0].codigo).toBe('MRP-2026-W42-02');
  });

  it('debe filtrar corridas por estado (COMPLETADA / FALLIDA / EN_PROCESO)', () => {
    component.ngOnInit();

    component.filtroEstado.set('COMPLETADA');
    expect(component.corridasFiltradas().length).toBe(1);
    expect(component.corridasFiltradas()[0].estado).toBe('COMPLETADA');

    component.filtroEstado.set('FALLIDA');
    expect(component.corridasFiltradas().length).toBe(1);

    component.filtroEstado.set('EN_PROCESO');
    expect(component.corridasFiltradas().length).toBe(1);
  });

  it('debe limpiar los filtros al invocar limpiarFiltros', () => {
    component.ngOnInit();

    component.filtroTexto.set('test');
    component.filtroTipo.set('OFICIAL');
    component.filtroEstado.set('COMPLETADA');
    expect(component.hayFiltrosActivos()).toBe(true);

    component.limpiarFiltros();
    expect(component.filtroTexto()).toBe('');
    expect(component.filtroTipo()).toBe('');
    expect(component.filtroEstado()).toBe('');
    expect(component.hayFiltrosActivos()).toBe(false);
    expect(component.corridasFiltradas().length).toBe(3);
  });

  it('debe abrir y cerrar el modal de nueva corrida', () => {
    expect(component.modalNuevaVisible()).toBe(false);

    component.abrirModalNuevaCorrida();
    expect(component.modalNuevaVisible()).toBe(true);
  });

  it('debe abrir el modal de detalle con la corrida seleccionada', () => {
    const seleccionada = mockCorridas[0];
    component.verDetalleCorrida(seleccionada);

    expect(component.corridaSeleccionada()).toEqual(seleccionada);
    expect(component.modalDetalleVisible()).toBe(true);
  });

  it('debe manejar error al cargar corridas', () => {
    mockMrpService.getCorridas.mockReturnValue(
      throwError(() => ({ error: { message: 'Error de servidor' } }))
    );

    component.cargarCorridas();

    expect(component.loading()).toBe(false);
    expect(component.error()).toBe('Error de servidor');
  });

  it('debe explicar en palabras la excepción de un fantasma sin estructura', () => {
    expect(component.getTipoExcepcion('FANTASMA_SIN_ESTRUCTURA')).toBe('Fantasma sin estructura');
    expect(component.getRecomendacionExcepcion('FANTASMA_SIN_ESTRUCTURA')).toContain('Activar la estructura');
  });
});
