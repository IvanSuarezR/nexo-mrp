import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { ReportesService } from '../services/reportes.service';
import { InformesComponent } from './informes.component';

function crear(modulos: string[]) {
  const servicio = {
    getCorridas: vi.fn().mockReturnValue(of([])),
    consultarAsistenteIa: vi.fn().mockReturnValue(
      of({
        habilitadoPorPlan: true,
        intencion: 'QUIEBRES_STOCK',
        preguntaOriginal: 'Resumen de estado de inventario',
        mensajeTexto: '**Alerta:** se detectaron **2 artículos** en riesgo <b>.',
        mensajeVoz: 'Se detectaron 2 artículos en riesgo.',
        tipoVisualizacion: 'TABLA',
        metadata: {},
        datos: [{ codigo: 'CA-1', cantidadFaltante: 186, semanaQuiebre: 45 }],
      }),
    ),
  };
  TestBed.configureTestingModule({
    imports: [InformesComponent],
    providers: [
      { provide: ReportesService, useValue: servicio },
      {
        provide: AuthService,
        useValue: {
          hasModule: (modulo: string) => modulos.includes(modulo),
          hasPermission: () => true,
          hasAnyRole: () => true,
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(InformesComponent);
  fixture.detectChanges();
  return { fixture, servicio };
}

describe('InformesComponent', () => {
  it('con el plan Avanzado muestra el asistente por voz y lo abre con un resumen', () => {
    const { fixture, servicio } = crear(['REPORTES', 'REPORTES_IA']);
    const pestana: HTMLButtonElement = fixture.nativeElement.querySelector('[data-testid="pestana-asistente"]');
    expect(pestana).toBeTruthy();

    pestana.click();
    fixture.detectChanges();

    expect(servicio.consultarAsistenteIa).toHaveBeenCalledWith('Resumen de estado de inventario');
    const respuesta: HTMLElement = fixture.nativeElement.querySelector('[data-testid="respuesta-asistente"]');
    // El énfasis se ve en negrita, sin asteriscos, y el texto del servidor no se interpreta como HTML.
    expect(respuesta.textContent).toBe('Alerta: se detectaron 2 artículos en riesgo <b>.');
    expect(respuesta.querySelectorAll('strong').length).toBe(2);
    const encabezados = [...fixture.nativeElement.querySelectorAll('th')].map((th: Element) => th.textContent?.trim());
    expect(encabezados).toEqual(['Código', 'Cantidad faltante', 'Semana de quiebre']);
    expect(fixture.nativeElement.textContent).toContain('Quiebres stock');
  });

  it('sin el módulo de voz del plan no muestra la pestaña', () => {
    const { fixture } = crear(['REPORTES']);
    expect(fixture.nativeElement.querySelector('[data-testid="pestana-asistente"]')).toBeNull();
  });
});
