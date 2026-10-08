import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ArticulosService } from '../../../core/services/articulos.service';
import { UnidadesMedidaService } from '../../../core/services/unidades-medida.service';
import { Articulos } from './articulos';

const articulo = {
  id: 1,
  idUnidad: 1,
  codigo: 'ART-1',
  descripcion: 'Artículo de prueba',
  tipo: 'MATERIA_PRIMA',
  origen: 'COMPRADO',
  leadTime: 2,
  consumoAnual: 10,
  activo: true,
  clasificacionAbc: null,
  abcManual: false,
};

function seedSession(roles: string[], permisos: string[]): void {
  const b64 = (o: object) => btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  sessionStorage.setItem('nexomrp.accessToken', `${b64({ alg: 'HS256' })}.${b64({ roles, permisos })}.sig`);
  sessionStorage.setItem(
    'nexomrp.currentUser',
    JSON.stringify({ id: '1', fullName: 'Test User', email: 't@t.com', roles }),
  );
}

describe('Articulos - permisos granulares', () => {
  let articulosService: Record<string, ReturnType<typeof vi.fn>>;

  function render(roles: string[], permisos: string[]) {
    seedSession(roles, permisos);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideRouter([]),
        { provide: ArticulosService, useValue: articulosService },
        { provide: UnidadesMedidaService, useValue: { getUnidadesMedida: vi.fn().mockReturnValue(of([])) } },
      ],
    });
    const fixture = TestBed.createComponent(Articulos);
    fixture.detectChanges();
    return fixture;
  }

  const q = (el: HTMLElement, title: string) => el.querySelector(`button[title="${title}"]`);

  beforeEach(() => {
    sessionStorage.clear();
    articulosService = {
      getArticulos: vi.fn().mockReturnValue(of([articulo])),
      disableArticulo: vi.fn().mockReturnValue(of(void 0)),
      updateArticulo: vi.fn().mockReturnValue(of(articulo)),
    };
  });

  it('sin permisos de escritura oculta crear, editar y desactivar', () => {
    const fixture = render(['COMPRADOR'], ['ARTICULOS_CONSULTAR']);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).not.toContain('Nuevo artículo');
    expect(el.textContent).not.toContain('Calcular ABC');
    expect(q(el, 'Editar artículo')).toBeNull();
    expect(q(el, 'Desactivar artículo')).toBeNull();
    expect(q(el, 'Ver detalle del artículo')).not.toBeNull();
  });

  it('cada permiso habilita únicamente su acción', () => {
    let el = render(['PLANIFICADOR'], ['ARTICULOS_CREAR']).nativeElement as HTMLElement;
    expect(el.textContent).toContain('Nuevo artículo');
    expect(q(el, 'Editar artículo')).toBeNull();
    expect(q(el, 'Desactivar artículo')).toBeNull();

    TestBed.resetTestingModule();
    sessionStorage.clear();
    el = render(['PLANIFICADOR'], ['ARTICULOS_EDITAR']).nativeElement as HTMLElement;
    expect(el.textContent).not.toContain('Nuevo artículo');
    expect(q(el, 'Editar artículo')).not.toBeNull();
    expect(q(el, 'Desactivar artículo')).toBeNull();

    TestBed.resetTestingModule();
    sessionStorage.clear();
    el = render(['PLANIFICADOR'], ['ARTICULOS_DESACTIVAR']).nativeElement as HTMLElement;
    expect(q(el, 'Editar artículo')).toBeNull();
    expect(q(el, 'Desactivar artículo')).not.toBeNull();
  });

  it('ADMINISTRADOR ve todas las acciones', () => {
    const el = render(['ADMINISTRADOR'], []).nativeElement as HTMLElement;
    expect(el.textContent).toContain('Nuevo artículo');
    expect(q(el, 'Editar artículo')).not.toBeNull();
    expect(q(el, 'Desactivar artículo')).not.toBeNull();
  });

  it('los métodos no ejecutan acciones sin permiso', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const comp = render(['COMPRADOR'], ['ARTICULOS_CONSULTAR']).componentInstance;
    comp.abrirModalCrear();
    comp.abrirModalEditar(articulo as never);
    comp.toggleEstado(articulo as never);
    expect(comp.showModal()).toBe(false);
    expect(articulosService['disableArticulo']).not.toHaveBeenCalled();
  });

  it('con ARTICULOS_DESACTIVAR el método desactiva', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    const comp = render(['PLANIFICADOR'], ['ARTICULOS_DESACTIVAR']).componentInstance;
    comp.toggleEstado(articulo as never);
    expect(articulosService['disableArticulo']).toHaveBeenCalledWith(1);
  });
});
