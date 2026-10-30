import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { BitacoraService } from '../services/bitacora.service';
import { Bitacora } from './bitacora';

describe('Bitacora', () => {
  let fixture: ComponentFixture<Bitacora>;
  const servicio = {
    consultar: vi.fn().mockReturnValue(
      of({
        registros: [
          {
            id: 7,
            fecha: '2026-10-28T08:00:00Z',
            usuario: 'admin@empresa.test',
            ip: '203.0.113.7',
            agente: 'Chrome',
            metodo: 'POST',
            ruta: '/api/articulos',
            operacion: 'CREAR',
            accion: 'CatalogController.create',
            entidad: 'articulos',
            idEntidad: null,
            resultado: 201,
            datos: '{"codigo":"PT-1"}',
            hash: 'a'.repeat(64),
          },
        ],
        total: 1,
        pagina: 0,
        tamano: 20,
        archivosCifrados: true,
      }),
    ),
    verificar: vi.fn().mockReturnValue(
      of({ integra: false, registrosVerificados: 6, registroRoto: 4, detalle: 'El contenido del registro fue modificado.' }),
    ),
  };

  beforeEach(async () => {
    servicio.consultar.mockClear();
    await TestBed.configureTestingModule({
      imports: [Bitacora],
      providers: [
        { provide: BitacoraService, useValue: servicio },
        { provide: AuthService, useValue: { esSuperAdmin: () => false } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(Bitacora);
    fixture.detectChanges();
  });

  it('muestra los registros con usuario, operación, petición, IP y resultado', () => {
    const texto: string = fixture.nativeElement.textContent;
    expect(texto).toContain('admin@empresa.test');
    expect(texto).toContain('Crear');
    expect(texto).toContain('/api/articulos');
    expect(texto).toContain('203.0.113.7');
    expect(texto).toContain('Copia cifrada activa');
  });

  it('envía los filtros al buscar y vuelve a la primera página', () => {
    const componente = fixture.componentInstance;
    componente.filtro.operacion = 'ACCESO_DENEGADO';
    componente.pagina.set(3);
    componente.buscar();
    expect(servicio.consultar).toHaveBeenLastCalledWith(
      expect.objectContaining({ operacion: 'ACCESO_DENEGADO' }),
      0,
      20,
    );
  });

  it('indica dónde se rompe la cadena al verificar', () => {
    fixture.componentInstance.verificar();
    fixture.detectChanges();
    const texto: string = fixture.nativeElement.textContent;
    expect(texto).toContain('Se detectó una alteración');
    expect(texto).toContain('#4');
  });
});
