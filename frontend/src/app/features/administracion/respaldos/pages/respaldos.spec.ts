import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { RespaldosService } from '../services/respaldos.service';
import { Respaldos } from './respaldos';

describe('Respaldos', () => {
  let fixture: ComponentFixture<Respaldos>;
  const servicio = {
    modulos: vi.fn().mockReturnValue(
      of([
        { codigo: 'CATALOGO', nombre: 'Catálogo de artículos' },
        { codigo: 'INVENTARIO', nombre: 'Almacenes e inventario' },
        { codigo: 'CONFIGURACION', nombre: 'Configuración y personalización', descripcion: 'Parámetros, calendario, colores, logo y menú.' },
      ]),
    ),
    listar: vi.fn().mockReturnValue(
      of([
        {
          id: 3,
          tipo: 'AUTOMATICO',
          creadoEn: '2026-10-28T06:00:00Z',
          modulos: ['TODOS'],
          tamanoBytes: 20480,
          registros: 150,
          creadoPor: 'sistema',
          checksum: 'a'.repeat(64),
          estado: 'COMPLETADO',
        },
      ]),
    ),
    programacion: vi.fn().mockReturnValue(
      of({ disponible: false, activo: false, frecuencia: 'DIARIA', hora: 2, retener: 7, ultimoRespaldo: null }),
    ),
    generar: vi.fn().mockReturnValue(of({ registros: 10 })),
    restaurar: vi.fn(),
  };
  const tema = { loadAuthenticated: vi.fn().mockReturnValue(of({})) };

  beforeEach(async () => {
    servicio.generar.mockClear();
    tema.loadAuthenticated.mockClear();
    await TestBed.configureTestingModule({
      imports: [Respaldos],
      providers: [
        MessageService,
        ConfirmationService,
        { provide: RespaldosService, useValue: servicio },
        { provide: TenantThemeService, useValue: tema },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(Respaldos);
    fixture.detectChanges();
  });

  it('lista los respaldos con su tipo, módulos y origen', () => {
    const texto: string = fixture.nativeElement.textContent;
    expect(texto).toContain('Automático');
    expect(texto).toContain('Todos los módulos');
    expect(texto).toContain('Programado');
    expect(texto).toContain('20.0 KB');
  });

  it('avisa cuando el plan no incluye respaldos automáticos', () => {
    expect(fixture.nativeElement.textContent).toContain('Tu plan no incluye respaldos automáticos');
  });

  it('genera un respaldo solo de los módulos elegidos', () => {
    const componente = fixture.componentInstance;
    componente.alternarModulo('INVENTARIO');
    componente.generar();
    expect(servicio.generar).toHaveBeenCalledWith(['INVENTARIO']);
  });

  it('muestra qué guarda cada módulo', () => {
    expect(fixture.nativeElement.textContent).toContain('Parámetros, calendario, colores');
  });

  /** Restaurar la configuración sin refrescar el tema parecía no hacer nada: la base sí cambiaba. */
  it('aplica la apariencia de la empresa al restaurar la configuración, y solo entonces', () => {
    const respuesta = (modulos: string[]) => of({ modo: 'MODULOS', modulos, filasPorModulo: {}, totalFilas: 1, duracionMs: 5 });
    const confirmacion = TestBed.inject(ConfirmationService);
    const respaldo = { id: 3, modulos: ['TODOS'], creadoEn: '2026-10-28T06:00:00Z', registros: 1 } as never;
    vi.spyOn(confirmacion, 'confirm').mockImplementation((opciones) => {
      opciones.accept?.();
      return confirmacion;
    });
    const componente = fixture.componentInstance;

    servicio.restaurar.mockReturnValue(respuesta(['CATALOGO']));
    componente.abrirRestauracion(respaldo);
    componente.confirmarRestauracion();
    expect(tema.loadAuthenticated).not.toHaveBeenCalled();

    servicio.restaurar.mockReturnValue(respuesta(['CONFIGURACION']));
    componente.abrirRestauracion(respaldo);
    componente.confirmarRestauracion();
    expect(tema.loadAuthenticated).toHaveBeenCalledOnce();
    expect(componente.restaurarDe()).toBeNull();
  });
});
