import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MrpCorridaResponse, OrdenPlanificadaResponse } from '../../models/mrp.models';
import { MrpService } from '../../services/mrp.service';
import { OrdenesPlanificadasPage } from './ordenes-planificadas';

describe('OrdenesPlanificadasPage Component', () => {
  let component: OrdenesPlanificadasPage;
  let mockMrpService: {
    getCorridas: ReturnType<typeof vi.fn>;
    getOrdenes: ReturnType<typeof vi.fn>;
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
      observaciones: 'Corrida semanal oficial',
      totalArticulosProcesados: 12,
      totalOrdenesGeneradas: 2,
    },
    {
      id: 2,
      empresaId: 1,
      codigo: 'MRP-2026-W42-02',
      fechaEjecucion: '2026-10-15T10:00:00Z',
      tipo: 'SIMULACION',
      estado: 'COMPLETADA',
      observaciones: 'Simulación',
      totalArticulosProcesados: 8,
      totalOrdenesGeneradas: 1,
    },
  ];

  const mockOrdenes: OrdenPlanificadaResponse[] = [
    {
      id: 101,
      corridaId: 2,
      articuloId: 1,
      articuloCodigo: 'MESA-001',
      articuloDescripcion: 'Mesa de Madera Rústica',
      tipoOrden: 'PRODUCCION',
      cantidad: 50,
      fechaRequerida: '2026-10-25',
      fechaLiberacion: '2026-10-18',
      semanaPeriodo: 43,
      estado: 'PLANIFICADA',
    },
    {
      id: 102,
      corridaId: 2,
      articuloId: 2,
      articuloCodigo: 'PATAS-MAD',
      articuloDescripcion: 'Juego de Patas de Madera',
      tipoOrden: 'COMPRA',
      cantidad: 200,
      fechaRequerida: '2026-10-18',
      fechaLiberacion: '2026-10-11',
      semanaPeriodo: 42,
      estado: 'PLANIFICADA',
    },
  ];

  beforeEach(async () => {
    mockMrpService = {
      getCorridas: vi.fn().mockReturnValue(of(mockCorridas)),
      getOrdenes: vi.fn().mockReturnValue(of(mockOrdenes)),
    };

    mockMessageService = {
      add: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [OrdenesPlanificadasPage],
      providers: [
        provideRouter([]),
        { provide: MrpService, useValue: mockMrpService },
        { provide: MessageService, useValue: mockMessageService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(OrdenesPlanificadasPage);
    component = fixture.componentInstance;
  });

  it('debe crearse e inicializarse cargando corridas y autoseleccionando la más reciente', () => {
    component.ngOnInit();

    expect(mockMrpService.getCorridas).toHaveBeenCalled();
    // La más reciente es id: 2 (2026-10-15)
    expect(component.corridaSeleccionadaId()).toBe(2);
    expect(mockMrpService.getOrdenes).toHaveBeenCalledWith(2);
    expect(component.ordenes().length).toBe(2);
    expect(component.loadingCorridas()).toBe(false);
    expect(component.loadingOrdenes()).toBe(false);
  });

  it('debe calcular métricas KPI correctamente', () => {
    component.ngOnInit();

    expect(component.totalOrdenes()).toBe(2);
    expect(component.conteoProduccion()).toBe(1);
    expect(component.conteoCompra()).toBe(1);
    expect(component.totalCantidadProyectada()).toBe(250);
  });

  it('debe filtrar órdenes por texto de búsqueda', () => {
    component.ngOnInit();

    component.filtroTexto.set('MESA');
    expect(component.ordenesFiltradas().length).toBe(1);
    expect(component.ordenesFiltradas()[0].articuloCodigo).toBe('MESA-001');

    component.filtroTexto.set('Patas');
    expect(component.ordenesFiltradas().length).toBe(1);
    expect(component.ordenesFiltradas()[0].articuloCodigo).toBe('PATAS-MAD');

    component.filtroTexto.set('inexistente');
    expect(component.ordenesFiltradas().length).toBe(0);
  });

  it('debe filtrar órdenes por tipo (PRODUCCION / COMPRA)', () => {
    component.ngOnInit();

    component.filtroTipo.set('PRODUCCION');
    expect(component.ordenesFiltradas().length).toBe(1);
    expect(component.ordenesFiltradas()[0].tipoOrden).toBe('PRODUCCION');

    component.filtroTipo.set('COMPRA');
    expect(component.ordenesFiltradas().length).toBe(1);
    expect(component.ordenesFiltradas()[0].tipoOrden).toBe('COMPRA');
  });

  it('debe cambiar de corrida al invocar onCorridaChange', () => {
    component.ngOnInit();

    component.onCorridaChange(1);
    expect(component.corridaSeleccionadaId()).toBe(1);
    expect(mockMrpService.getOrdenes).toHaveBeenCalledWith(1);
  });

  it('debe restablecer filtros con limpiarFiltros', () => {
    component.filtroTexto.set('MESA');
    component.filtroTipo.set('PRODUCCION');
    component.filtroEstado.set('PLANIFICADA');

    expect(component.hayFiltrosActivos()).toBe(true);
    component.limpiarFiltros();

    expect(component.filtroTexto()).toBe('');
    expect(component.filtroTipo()).toBe('');
    expect(component.filtroEstado()).toBe('');
    expect(component.hayFiltrosActivos()).toBe(false);
  });

  it('debe manejar errores de carga en getCorridas', () => {
    mockMrpService.getCorridas.mockReturnValue(
      throwError(() => ({ error: { message: 'Error de servidor' } })),
    );

    component.cargarCorridas();

    expect(component.loadingCorridas()).toBe(false);
    expect(component.error()).toBe('Error de servidor');
  });
});
