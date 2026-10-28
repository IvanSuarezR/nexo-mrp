import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MrpCorridaResponse, MrpMatrizFilaResponse } from '../../models/mrp.models';
import { MrpService } from '../../services/mrp.service';
import { CorridaDetalleDialog } from './corrida-detalle-dialog';

describe('CorridaDetalleDialog matriz HU-37', () => {
  const corrida: MrpCorridaResponse = {
    id: 7,
    empresaId: 1,
    codigo: 'MRP-TEST',
    fechaEjecucion: '2026-10-20T10:00:00Z',
    tipo: 'OFICIAL',
    estado: 'COMPLETADA',
    totalArticulosProcesados: 1,
    totalOrdenesGeneradas: 0,
  };

  const fila: MrpMatrizFilaResponse = {
    id: 1,
    corridaId: 7,
    articuloId: 12,
    articuloCodigo: 'PT-12',
    articuloDescripcion: 'Artículo de prueba',
    unidadMedida: 'PZA',
    periodoSemana: 1,
    anio: 2027,
    necesidadesBrutas: 10,
    recepcionesProgramadas: 0,
    inventarioProyectado: 5,
    necesidadesNetas: 5,
    recepcionOrdenesPlanificadas: 5,
    liberacionOrdenes: 5,
  };

  const excepciones = [
    {
      id: 21,
      corridaId: 7,
      articuloId: 12,
      articuloCodigo: 'PT-12',
      tipoExcepcion: 'ORDEN_CANCELADA',
      severidad: 'CRITICA' as const,
      descripcion: 'La orden dejó de estar planificada.',
      fechaGeneracion: '2026-10-20T10:00:00Z',
      resuelto: false,
    },
    {
      id: 22,
      corridaId: 7,
      articuloId: 12,
      articuloCodigo: 'PT-12',
      tipoExcepcion: 'ORDEN_ADELANTADA',
      severidad: 'INFORMATIVA' as const,
      descripcion: 'La orden se adelantó.',
      fechaGeneracion: '2026-10-20T10:00:00Z',
      resuelto: false,
    },
  ];

  let fixture: ComponentFixture<CorridaDetalleDialog>;
  let mrpServiceMock: {
    getOrdenes: ReturnType<typeof vi.fn>;
    getMatriz: ReturnType<typeof vi.fn>;
    getExcepciones: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    mrpServiceMock = {
      getOrdenes: vi.fn().mockReturnValue(of([])),
      getMatriz: vi.fn().mockReturnValue(of([])),
      getExcepciones: vi.fn().mockReturnValue(of([])),
    };

    await TestBed.configureTestingModule({
      imports: [CorridaDetalleDialog],
      providers: [{ provide: MrpService, useValue: mrpServiceMock }],
    }).compileComponents();
  });

  async function renderMatrix(response: Observable<MrpMatrizFilaResponse[]>) {
    mrpServiceMock.getMatriz.mockReturnValue(response);
    fixture = TestBed.createComponent(CorridaDetalleDialog);
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('corrida', corrida);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.componentInstance.tabActiva.set('matriz');
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('muestra las filas recibidas', async () => {
    const element = await renderMatrix(of([fila]));

    expect(element.textContent).toContain('PT-12');
    expect(element.textContent).toContain('Sem 1 / 2027');
    expect(element.textContent).not.toContain('No se pudo cargar la matriz MRP');
  });

  it('muestra un estado vacío cuando la consulta responde sin filas', async () => {
    const element = await renderMatrix(of([]));

    expect(element.textContent).toContain('No hay registros de matriz APICS');
    expect(element.textContent).not.toContain('No se pudo cargar la matriz MRP');
  });

  it('distingue un error HTTP de una respuesta vacía', async () => {
    const element = await renderMatrix(throwError(() => new Error('Error de red')));

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'No se pudo cargar la matriz MRP'
    );
    expect(element.textContent).not.toContain('No hay registros de matriz APICS');
  });

  it('descarta la matriz anterior al fallar la carga de otra corrida', async () => {
    mrpServiceMock.getMatriz
      .mockReturnValueOnce(of([fila]))
      .mockReturnValueOnce(throwError(() => new Error('Error de red')));
    fixture = TestBed.createComponent(CorridaDetalleDialog);
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('corrida', corrida);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(fixture.componentInstance.matriz()).toEqual([fila]);
    expect(fixture.componentInstance.articulosOpcionesMatriz()).toContainEqual({
      label: 'PT-12 - Artículo de prueba',
      value: 12,
    });

    fixture.componentRef.setInput('corrida', { ...corrida, id: 8, codigo: 'MRP-TEST-2' });
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.componentInstance.tabActiva.set('matriz');
    fixture.detectChanges();

    const element = fixture.nativeElement as HTMLElement;
    expect(fixture.componentInstance.matriz()).toEqual([]);
    expect(fixture.componentInstance.articulosOpcionesMatriz()).toEqual([
      { label: 'Todos los artículos', value: null },
    ]);
    expect(element.textContent).toContain('Matriz APICS (0)');
    expect(element.textContent).not.toContain('PT-12 - Artículo de prueba');
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'No se pudo cargar la matriz MRP'
    );
  });

  it('muestra severidad y filtra excepciones por tipo y severidad', async () => {
    mrpServiceMock.getExcepciones.mockReturnValue(of(excepciones));
    fixture = TestBed.createComponent(CorridaDetalleDialog);
    fixture.componentRef.setInput('visible', true);
    fixture.componentRef.setInput('corrida', corrida);
    fixture.detectChanges();
    await fixture.whenStable();

    fixture.componentInstance.tabActiva.set('excepciones');
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('CRITICA');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('INFORMATIVA');

    fixture.componentInstance.filtroTipoExcepcion.set('ORDEN_CANCELADA');
    fixture.componentInstance.filtroSeveridadExcepcion.set('CRITICA');
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(fixture.componentInstance.excepcionesFiltradas()).toEqual([excepciones[0]]);
    expect(element.textContent).toContain('La orden dejó de estar planificada.');
    expect(element.textContent).not.toContain('La orden se adelantó.');
  });
});
