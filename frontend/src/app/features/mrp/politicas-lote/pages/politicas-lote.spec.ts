import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { ParametroPlanificacionResponse } from '@shared/models/planificacion.model';
import { MrpService } from '../../services/mrp.service';
import { PoliticasLotePage } from './politicas-lote';

describe('PoliticasLotePage Component (HU-20)', () => {
  let component: PoliticasLotePage;
  let mockMrpService: {
    getArticulos: ReturnType<typeof vi.fn>;
    getParametrosPlanificacion: ReturnType<typeof vi.fn>;
    updateParametrosPlanificacion: ReturnType<typeof vi.fn>;
  };
  let mockMessageService: {
    add: ReturnType<typeof vi.fn>;
  };

  const mockArticulos: ArticuloResponse[] = [
    {
      id: 1,
      idUnidad: 1,
      nombreUnidad: 'Pieza',
      simboloUnidad: 'PZA',
      codigo: 'PT-001',
      descripcion: 'Mesa Industrial de Madera',
      tipo: 'PRODUCTO_TERMINADO',
      origen: 'FABRICADO',
      leadTime: 7,
      clasificacionAbc: 'A',
      lowLevelCode: 0,
      activo: true,
      consumoAnual: 1200,
      abcManual: false,
      creadoEn: '2026-01-01T00:00:00Z',
    },
    {
      id: 2,
      idUnidad: 1,
      nombreUnidad: 'Pieza',
      simboloUnidad: 'PZA',
      codigo: 'MP-001',
      descripcion: 'Tablón de Roble 2x4',
      tipo: 'MATERIA_PRIMA',
      origen: 'COMPRADO',
      leadTime: 3,
      clasificacionAbc: 'B',
      lowLevelCode: 1,
      activo: true,
      consumoAnual: 4800,
      abcManual: false,
      creadoEn: '2026-01-01T00:00:00Z',
    },
    {
      id: 3,
      idUnidad: 1,
      nombreUnidad: 'Pieza',
      simboloUnidad: 'PZA',
      codigo: 'SE-001',
      descripcion: 'Estructura Metálica Base',
      tipo: 'SUBENSAMBLE',
      origen: 'FABRICADO',
      leadTime: 5,
      clasificacionAbc: 'A',
      lowLevelCode: 1,
      activo: true,
      consumoAnual: 600,
      abcManual: false,
      creadoEn: '2026-01-01T00:00:00Z',
    },
  ];

  const mockParametros: Record<number, ParametroPlanificacionResponse> = {
    1: {
      id: 10,
      idArticulo: 1,
      codigoArticulo: 'PT-001',
      descripcionArticulo: 'Mesa Industrial de Madera',
      stockSeguridad: 10,
      puntoReorden: 25,
      loteMinimo: 1,
      loteMultiplo: 1,
      politicaLote: 'LOTE_A_LOTE',
      periodosPoq: 2,
    },
    2: {
      id: 20,
      idArticulo: 2,
      codigoArticulo: 'MP-001',
      descripcionArticulo: 'Tablón de Roble 2x4',
      stockSeguridad: 50,
      puntoReorden: 100,
      loteMinimo: 50,
      loteMultiplo: 25,
      politicaLote: 'CANTIDAD_FIJA',
      periodosPoq: 2,
    },
    3: {
      id: 30,
      idArticulo: 3,
      codigoArticulo: 'SE-001',
      descripcionArticulo: 'Estructura Metálica Base',
      stockSeguridad: 5,
      puntoReorden: 15,
      loteMinimo: 1,
      loteMultiplo: 1,
      politicaLote: 'POQ',
      periodosPoq: 3,
    },
  };

  beforeEach(async () => {
    mockMrpService = {
      getArticulos: vi.fn().mockReturnValue(of(mockArticulos)),
      getParametrosPlanificacion: vi.fn().mockImplementation((id: number) => {
        return of(mockParametros[id]);
      }),
      updateParametrosPlanificacion: vi.fn(),
    };

    mockMessageService = {
      add: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [PoliticasLotePage],
      providers: [
        provideRouter([]),
        { provide: MrpService, useValue: mockMrpService },
        { provide: MessageService, useValue: mockMessageService },
      ],
    }).compileComponents();

    const fixture = TestBed.createComponent(PoliticasLotePage);
    component = fixture.componentInstance;
  });

  it('debe crearse y cargar artículos con sus parámetros de planificación al inicializar', () => {
    component.ngOnInit();

    expect(mockMrpService.getArticulos).toHaveBeenCalled();
    expect(mockMrpService.getParametrosPlanificacion).toHaveBeenCalledTimes(3);
    expect(component.totalArticulos()).toBe(3);
    expect(component.loading()).toBe(false);
  });

  it('debe calcular métricas de resumen por tipo de política (L4L, Fija, POQ)', () => {
    component.ngOnInit();

    expect(component.conteoLoteALote()).toBe(1);
    expect(component.conteoCantidadFija()).toBe(1);
    expect(component.conteoPoq()).toBe(1);
  });

  it('debe filtrar artículos por texto (código o descripción)', () => {
    component.ngOnInit();

    component.filtroTexto.set('MP-001');
    expect(component.articulosFiltrados().length).toBe(1);
    expect(component.articulosFiltrados()[0].articulo.codigo).toBe('MP-001');

    component.filtroTexto.set('madera');
    expect(component.articulosFiltrados().length).toBe(1);
    expect(component.articulosFiltrados()[0].articulo.codigo).toBe('PT-001');
  });

  it('debe filtrar artículos por política de lote (POQ / CANTIDAD_FIJA / LOTE_A_LOTE)', () => {
    component.ngOnInit();

    component.filtroPolitica.set('POQ');
    expect(component.articulosFiltrados().length).toBe(1);
    expect(component.articulosFiltrados()[0].articulo.codigo).toBe('SE-001');

    component.filtroPolitica.set('CANTIDAD_FIJA');
    expect(component.articulosFiltrados().length).toBe(1);
    expect(component.articulosFiltrados()[0].articulo.codigo).toBe('MP-001');
  });

  it('debe filtrar artículos por tipo (PRODUCTO_TERMINADO, MATERIA_PRIMA, etc.)', () => {
    component.ngOnInit();

    component.filtroTipo.set('MATERIA_PRIMA');
    expect(component.articulosFiltrados().length).toBe(1);
    expect(component.articulosFiltrados()[0].articulo.codigo).toBe('MP-001');
  });

  it('debe limpiar los filtros al invocar limpiarFiltros', () => {
    component.ngOnInit();

    component.filtroTexto.set('test');
    component.filtroPolitica.set('POQ');
    component.filtroTipo.set('SUBENSAMBLE');
    expect(component.hayFiltrosActivos()).toBe(true);

    component.limpiarFiltros();
    expect(component.filtroTexto()).toBe('');
    expect(component.filtroPolitica()).toBe('');
    expect(component.filtroTipo()).toBe('');
    expect(component.hayFiltrosActivos()).toBe(false);
    expect(component.articulosFiltrados().length).toBe(3);
  });

  it('debe abrir el modal de configuración con el artículo seleccionado', () => {
    const art = mockArticulos[0];
    component.abrirModalConfiguracion(art);

    expect(component.articuloSeleccionado()).toEqual(art);
    expect(component.dialogVisible()).toBe(true);
  });

  it('debe actualizar los parámetros reactivamente al recibir evento guardado', () => {
    component.ngOnInit();

    const paramsActualizados: ParametroPlanificacionResponse = {
      id: 10,
      idArticulo: 1,
      codigoArticulo: 'PT-001',
      descripcionArticulo: 'Mesa Industrial de Madera',
      stockSeguridad: 20,
      puntoReorden: 40,
      loteMinimo: 1,
      loteMultiplo: 1,
      politicaLote: 'POQ',
      periodosPoq: 4,
    };

    component.onParametrosGuardados(paramsActualizados);

    const art1 = component.articulosConPolitica().find((i) => i.articulo.id === 1);
    expect(art1?.parametros?.politicaLote).toBe('POQ');
    expect(art1?.parametros?.periodosPoq).toBe(4);
    expect(art1?.parametros?.stockSeguridad).toBe(20);
  });

  it('debe manejar error al consultar artículos', () => {
    mockMrpService.getArticulos.mockReturnValue(
      throwError(() => ({ error: { message: 'Fallo de conexión con catálogo' } }))
    );

    component.cargarDatos();

    expect(component.loading()).toBe(false);
    expect(component.error()).toBe('Fallo de conexión con catálogo');
  });
});
