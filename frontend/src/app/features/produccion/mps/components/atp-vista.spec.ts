import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { AtpResponse } from '../models/mps.models';
import { MpsService } from '../services/mps.service';
import { AtpVista } from './atp-vista';

const articulo: ArticuloResponse = {
  id: 5,
  codigo: 'PT-001',
  descripcion: 'Mesa plegable',
  tipo: 'PRODUCTO_TERMINADO',
} as ArticuloResponse;

const atpConSobreventa: AtpResponse = {
  idArticulo: 5,
  codigoArticulo: 'PT-001',
  descripcionArticulo: 'Mesa plegable',
  unidadMedida: 'un',
  stockInicial: 15,
  periodos: [
    { anio: 2026, semanaPeriodo: 43, mps: 100, pedidosFirmes: 40, atp: 75 },
    { anio: 2026, semanaPeriodo: 45, mps: 80, pedidosFirmes: 110, atp: -30 },
  ],
};

describe('AtpVista - Disponible para prometer (HU-18)', () => {
  let mpsServiceMock: Partial<MpsService>;

  function render() {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        { provide: MpsService, useValue: mpsServiceMock },
      ],
    });
    const fixture = TestBed.createComponent(AtpVista);
    fixture.componentRef.setInput('articulos', [articulo]);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    mpsServiceMock = {
      getAtp: vi.fn().mockReturnValue(of(atpConSobreventa)),
    };
  });

  it('exige seleccionar un artículo antes de consultar', () => {
    const fixture = render();
    const comp = fixture.componentInstance;

    comp.consultar();
    fixture.detectChanges();

    expect(mpsServiceMock.getAtp).not.toHaveBeenCalled();
    expect(comp.error()).toContain('Selecciona un producto terminado');
  });

  it('consulta el ATP con el artículo y los filtros elegidos', () => {
    const fixture = render();
    const comp = fixture.componentInstance;

    comp.idArticulo.set(5);
    comp.anio.set(2026);
    comp.semanaDesde.set(40);
    comp.semanaHasta.set(50);
    comp.consultar();
    fixture.detectChanges();

    expect(mpsServiceMock.getAtp).toHaveBeenCalledWith(5, {
      anio: 2026,
      semanaDesde: 40,
      semanaHasta: 50,
    });
    expect(comp.resultado()).not.toBeNull();
    expect(comp.totalAtp()).toBe(45);
  });

  it('pinta el ATP negativo en rojo y expone el stock inicial', () => {
    const fixture = render();
    const comp = fixture.componentInstance;

    comp.idArticulo.set(5);
    comp.consultar();
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const negativo = Array.from(el.querySelectorAll('span')).find(
      (s) => s.textContent?.trim() === '-30',
    );

    expect(negativo).toBeDefined();
    expect(negativo?.className).toContain('text-[#DC2626]');
    expect(el.textContent).toContain('15');
    expect(el.textContent).toContain('Mesa plegable');
  });

  it('calcula el porcentaje de la barra respecto al mayor |ATP|', () => {
    const fixture = render();
    const comp = fixture.componentInstance;

    comp.idArticulo.set(5);
    comp.consultar();
    fixture.detectChanges();

    // |ATP| máximos: 75 y 30 → 100% y 40%.
    expect(comp.barraPct(75)).toBe(100);
    expect(comp.barraPct(-30)).toBe(40);
    expect(comp.barraPct(null)).toBe(0);
  });
});
