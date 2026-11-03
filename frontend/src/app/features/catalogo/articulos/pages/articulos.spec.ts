import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ArticuloResponse } from '@shared/models/articulo.models';
import { TOKEN_KEY, USER_KEY } from '@core/auth/auth.service';
import { UnidadesMedidaService } from '../../unidades-medida/services/unidades-medida.service';
import { ArticulosService } from '../services/articulos.service';
import { ArticulosStore } from '../services/articulos.store';
import { ArticulosPage } from './articulos';

const mockArticulo: ArticuloResponse = {
  id: 1,
  idUnidad: 1,
  nombreUnidad: 'Unidad',
  simboloUnidad: 'un',
  codigo: 'ART-001',
  descripcion: 'Artículo de prueba',
  tipo: 'MATERIA_PRIMA',
  origen: 'COMPRADO',
  leadTime: 2,
  consumoAnual: 1200,
  activo: true,
  clasificacionAbc: 'A',
  abcManual: false,
  lowLevelCode: 0,
  creadoEn: '2026-01-01T00:00:00Z',
};

function seedSession(roles: string[], permisos: string[]): void {
  const b64 = (o: object) =>
    btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  sessionStorage.setItem(
    TOKEN_KEY,
    `${b64({ alg: 'HS256' })}.${b64({ roles, permisos })}.sig`
  );
  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({ id: '1', fullName: 'Test User', email: 'test@example.com', roles })
  );
}

describe('ArticulosPage - Catálogo y Permisos', () => {
  let articulosServiceMock: Partial<ArticulosService>;
  let unidadesServiceMock: Partial<UnidadesMedidaService>;
  let confirmationServiceMock: ConfirmationService;
  let messageServiceMock: MessageService;

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: ArticulosService, useValue: articulosServiceMock },
        { provide: UnidadesMedidaService, useValue: unidadesServiceMock },
        { provide: ConfirmationService, useValue: confirmationServiceMock },
        { provide: MessageService, useValue: messageServiceMock },
        ArticulosStore,
      ],
    });
    const fixture = TestBed.createComponent(ArticulosPage);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => {
    sessionStorage.clear();
    articulosServiceMock = {
      getArticulos: vi.fn().mockReturnValue(of([mockArticulo])),
      disableArticulo: vi.fn().mockReturnValue(of(void 0)),
      activateArticulo: vi.fn().mockReturnValue(of({ ...mockArticulo, activo: true })),
      updateArticulo: vi.fn().mockReturnValue(of(mockArticulo)),
      createArticulo: vi.fn().mockReturnValue(of(mockArticulo)),
      calcularAbc: vi.fn().mockReturnValue(of({ porValor: true, sinCosto: 0 })),
    };
    unidadesServiceMock = {
      getUnidadesMedida: vi.fn().mockReturnValue(of([{ id: 1, nombre: 'Unidad', simbolo: 'un' }])),
    };
    confirmationServiceMock = {
      confirm: vi.fn().mockImplementation((options: any) => {
        if (options.accept) options.accept();
        return confirmationServiceMock;
      }),
      close: vi.fn(),
    } as unknown as ConfirmationService;
    messageServiceMock = {
      add: vi.fn(),
      clear: vi.fn(),
    } as unknown as MessageService;
  });

  it('sin permisos de edición/creación/desactivación oculta las acciones protegidas', () => {
    const fixture = render(['COMPRADOR'], ['ARTICULOS_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).not.toContain('+ Nuevo artículo');
    expect(el.textContent).not.toContain('Calcular ABC');
    expect(el.querySelector('button[aria-label="Editar artículo"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar artículo"]')).toBeNull();
    expect(el.querySelector('button[aria-label="Ver detalle del artículo"]')).not.toBeNull();
  });

  it('con ARTICULOS_CREAR muestra el botón "Nuevo artículo"', () => {
    const fixture = render(['PLANIFICADOR'], ['ARTICULOS_CONSULTAR', 'ARTICULOS_CREAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo artículo');
    expect(el.querySelector('button .pi-plus')).not.toBeNull();
    expect(el.textContent).not.toContain('Calcular ABC');
  });

  it('con ARTICULOS_EDITAR muestra "Calcular ABC" y el botón editar en la tabla', () => {
    const fixture = render(['PLANIFICADOR'], ['ARTICULOS_CONSULTAR', 'ARTICULOS_EDITAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Calcular ABC');
    expect(el.querySelector('button[aria-label="Editar artículo"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar artículo"]')).toBeNull();
  });

  it('con ARTICULOS_DESACTIVAR muestra el botón desactivar en la tabla', () => {
    const fixture = render(['PLANIFICADOR'], ['ARTICULOS_CONSULTAR', 'ARTICULOS_DESACTIVAR']);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.querySelector('button[aria-label="Desactivar artículo"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Editar artículo"]')).toBeNull();
  });

  it('ADMINISTRADOR tiene acceso a todas las acciones de forma completa', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Nuevo artículo');
    expect(el.querySelector('button .pi-plus')).not.toBeNull();
    expect(el.textContent).toContain('Calcular ABC');
    expect(el.querySelector('button[aria-label="Editar artículo"]')).not.toBeNull();
    expect(el.querySelector('button[aria-label="Desactivar artículo"]')).not.toBeNull();
  });

  it('desactivar un artículo dispara el servicio de desactivación', () => {
    const fixture = render(['PLANIFICADOR'], ['ARTICULOS_CONSULTAR', 'ARTICULOS_DESACTIVAR']);
    const comp = fixture.componentInstance;

    comp.desactivarArticulo(mockArticulo);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(articulosServiceMock.disableArticulo).toHaveBeenCalledWith(1);
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Artículo desactivado' })
    );
  });

  it('reactivar un artículo inactivo llama a activateArticulo', () => {
    const fixture = render(['PLANIFICADOR'], ['ARTICULOS_CONSULTAR', 'ARTICULOS_DESACTIVAR']);
    const comp = fixture.componentInstance;
    const inactivo = { ...mockArticulo, activo: false };

    comp.reactivarArticulo(inactivo);

    expect(confirmationServiceMock.confirm).toHaveBeenCalled();
    expect(articulosServiceMock.activateArticulo).toHaveBeenCalledWith(1);
    expect(messageServiceMock.add).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'Artículo reactivado' })
    );
  });

  it('limpiar filtros restablece los valores del store', () => {
    const fixture = render(['ADMINISTRADOR'], []);
    const comp = fixture.componentInstance;

    comp.onTipoChange('PRODUCTO_TERMINADO');
    expect(comp.store.tipo()).toBe('PRODUCTO_TERMINADO');

    comp.limpiarFiltros();
    expect(comp.store.tipo()).toBe('');
    expect(comp.store.q()).toBe('');
    expect(comp.searchTerm()).toBe('');
  });
});
