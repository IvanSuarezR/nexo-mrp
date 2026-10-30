import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { RespaldosService } from '../services/respaldos.service';
import { Respaldos } from './respaldos';

describe('Respaldos', () => {
  let fixture: ComponentFixture<Respaldos>;
  const servicio = {
    modulos: vi.fn().mockReturnValue(
      of([
        { codigo: 'CATALOGO', nombre: 'Catálogo de artículos' },
        { codigo: 'INVENTARIO', nombre: 'Almacenes e inventario' },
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
  };

  beforeEach(async () => {
    servicio.generar.mockClear();
    await TestBed.configureTestingModule({
      imports: [Respaldos],
      providers: [MessageService, ConfirmationService, { provide: RespaldosService, useValue: servicio }],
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
});
