import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MrpCorridaResponse, PeggingFilaResponse } from '../../models/mrp.models';
import { MrpService } from '../../services/mrp.service';
import { PeggingArbol } from '../components/pegging-arbol';
import { PeggingPage } from './pegging';

const corrida: MrpCorridaResponse = {
  id: 7,
  empresaId: 1,
  codigo: 'MRP-2026-07',
  fechaEjecucion: '2026-10-19',
  tipo: 'OFICIAL',
  estado: 'COMPLETADA',
  totalArticulosProcesados: 3,
  totalOrdenesGeneradas: 2,
};

const filas: PeggingFilaResponse[] = [
  {
    id: 1,
    ordenPlanificadaId: 101,
    corridaId: 7,
    articuloId: 5,
    articuloCodigo: 'PT-001',
    articuloDescripcion: 'Mesa plegable',
    articuloPadreId: null,
    articuloPadreCodigo: null,
    pedidoOrigenId: 42,
    cantidadAsignada: 100,
    semanaPeriodo: 43,
  },
  {
    id: 2,
    ordenPlanificadaId: 102,
    corridaId: 7,
    articuloId: 9,
    articuloCodigo: 'MP-003',
    articuloDescripcion: 'Tornillo 5mm',
    articuloPadreId: 5,
    articuloPadreCodigo: 'PT-001',
    pedidoOrigenId: 42,
    cantidadAsignada: 400,
    semanaPeriodo: 41,
  },
  {
    id: 3,
    ordenPlanificadaId: 103,
    corridaId: 7,
    articuloId: 9,
    articuloCodigo: 'MP-003',
    articuloDescripcion: 'Tornillo 5mm',
    articuloPadreId: 5,
    articuloPadreCodigo: 'PT-001',
    pedidoOrigenId: null,
    cantidadAsignada: 50,
    semanaPeriodo: 44,
  },
];

describe('Pegging', () => {
  let mrpServiceMock: Partial<MrpService>;

  function renderPage(corridaParam: string | null = null) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: convertToParamMap(corridaParam ? { corrida: corridaParam } : {}),
            },
          },
        },
        { provide: MrpService, useValue: mrpServiceMock },
      ],
    });
    const fixture = TestBed.createComponent(PeggingPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    mrpServiceMock = {
      getCorridas: vi.fn().mockReturnValue(of([corrida])),
      getArticulos: vi.fn().mockReturnValue(of([])),
      getPegging: vi.fn().mockReturnValue(of(filas)),
    };
  });

  it('abre con la corrida del query param y consulta su pegging', () => {
    const fixture = renderPage('7');
    const comp = fixture.componentInstance;

    expect(comp.corridaId()).toBe(7);
    expect(mrpServiceMock.getPegging).toHaveBeenCalledWith(7, null);
    expect(comp.consultado()).toBe(true);
    expect(comp.totalFilas()).toBe(3);
    expect(comp.totalAsignado()).toBe(550);
  });

  it('no ofrece filtrar por un artículo fantasma, que no tiene filas de pegging', () => {
    mrpServiceMock.getArticulos = vi.fn().mockReturnValue(
      of([
        { id: 1, codigo: 'PT-ROPERO', descripcion: 'Ropero', origen: 'FABRICADO' },
        { id: 2, codigo: 'SE-KIT', descripcion: 'Juego de herrajes', origen: 'FANTASMA' },
      ]),
    );

    const opciones = renderPage().componentInstance.articuloOpciones();

    expect(opciones.map((o) => o.value)).toEqual([null, 1]);
  });

  it('sin corrida seleccionada no consulta y pide elegir una', () => {
    const fixture = renderPage();
    const comp = fixture.componentInstance;

    expect(mrpServiceMock.getPegging).not.toHaveBeenCalled();

    comp.consultar();

    expect(comp.error()).toContain('Selecciona una corrida MRP');
    expect(mrpServiceMock.getPegging).not.toHaveBeenCalled();
  });

  it('al cambiar de corrida limpia el resultado y al filtrar por artículo reconsulta', () => {
    const fixture = renderPage('7');
    const comp = fixture.componentInstance;

    comp.onCorridaChange(8);
    expect(comp.filas()).toEqual([]);
    expect(comp.consultado()).toBe(false);

    comp.corridaId.set(7);
    comp.onArticuloChange(9);
    expect(mrpServiceMock.getPegging).toHaveBeenLastCalledWith(7, 9);
  });

  it('muestra el árbol cuando hay corrida seleccionada', () => {
    const fixture = renderPage('7');
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('app-pegging-arbol')).not.toBeNull();
  });
});

describe('PeggingArbol - agrupación por pedido de origen', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient()] });
  });

  it('agrupa por pedidoOrigenId y separa los componentes sin pedido', () => {
    const fixture = TestBed.createComponent(PeggingArbol);
    fixture.componentRef.setInput('filas', filas);
    fixture.detectChanges();

    const grupos = fixture.componentInstance.grupos();

    expect(grupos.length).toBe(2);
    expect(grupos[0].pedidoOrigenId).toBe(42);
    expect(grupos[0].filas.length).toBe(2);
    expect(grupos[0].totalAsignado).toBe(500);
    // El grupo "sin pedido" se ordena al final.
    expect(grupos[1].pedidoOrigenId).toBeNull();
    expect(grupos[1].clave).toBe('sin-pedido');
  });

  it('colapsa por defecto y expande/colapsa por grupo y en bloque', () => {
    const fixture = TestBed.createComponent(PeggingArbol);
    fixture.componentRef.setInput('filas', filas);
    fixture.detectChanges();

    const comp = fixture.componentInstance;

    expect(comp.esExpandido('pedido-42')).toBe(false);
    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('Tornillo 5mm');

    comp.toggle('pedido-42');
    fixture.detectChanges();
    expect(comp.esExpandido('pedido-42')).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Tornillo 5mm');

    comp.expandirTodos();
    expect(comp.esExpandido('sin-pedido')).toBe(true);

    comp.colapsarTodos();
    expect(comp.esExpandido('pedido-42')).toBe(false);
  });
});
