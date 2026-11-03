import { TestBed } from '@angular/core/testing';
import { NavigationError, provideRouter, RedirectCommand, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { esModuloNoCargado, recargarSiNoCargoElModulo } from './modulo-no-cargado';

const DESTINO = '/produccion/pedidos-clientes/nuevo';
const FALLO_CHROME = 'Failed to fetch dynamically imported module: https://web/chunk-B4wL9dBZ.js';

describe('recargarSiNoCargoElModulo', () => {
  const abrir = vi.fn();
  const avisar = vi.fn();

  function fallar(mensaje: string, url = DESTINO): RedirectCommand | void {
    const evento = new NavigationError(1, url, new TypeError(mensaje));
    return TestBed.runInInjectionContext(() => recargarSiNoCargoElModulo(evento, abrir));
  }

  beforeEach(() => {
    sessionStorage.clear();
    abrir.mockClear();
    avisar.mockClear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: MessageService, useValue: { add: avisar } }],
    });
  });

  it('abre desde cero la pantalla a la que se iba', () => {
    expect(fallar(FALLO_CHROME)).toBeUndefined();

    expect(abrir).toHaveBeenCalledWith(DESTINO);
    expect(avisar).not.toHaveBeenCalled();
  });

  it('si vuelve a fallar enseguida avisa en vez de recargar sin fin, y sigue en su pantalla', () => {
    TestBed.inject(Router).navigated = true;
    fallar(FALLO_CHROME);

    expect(fallar(FALLO_CHROME)).toBeUndefined();

    expect(abrir).toHaveBeenCalledTimes(1);
    expect(avisar).toHaveBeenCalledWith(
      expect.objectContaining({ summary: 'No se pudo abrir la pantalla' }),
    );
  });

  it('si no hay ninguna pantalla abierta lleva al inicio, para no dejar la página en blanco', () => {
    fallar(FALLO_CHROME);

    const redireccion = fallar(FALLO_CHROME);

    expect(redireccion).toBeInstanceOf(RedirectCommand);
    expect((redireccion as RedirectCommand).redirectTo.toString()).toBe('/');
    expect(avisar).toHaveBeenCalledTimes(1);
  });

  it('si lo que no carga es el inicio no redirige: sería un ciclo', () => {
    fallar(FALLO_CHROME, '/');

    expect(fallar(FALLO_CHROME, '/')).toBeUndefined();
  });

  it('otros errores de navegación no recargan', () => {
    expect(fallar('Cannot match any routes')).toBeUndefined();

    expect(abrir).not.toHaveBeenCalled();
    expect(avisar).not.toHaveBeenCalled();
  });

  it('reconoce el mensaje de cada navegador', () => {
    expect(esModuloNoCargado(new TypeError(FALLO_CHROME))).toBe(true);
    expect(esModuloNoCargado(new TypeError('Importing a module script failed.'))).toBe(true);
    expect(esModuloNoCargado(new TypeError('error loading dynamically imported module: x'))).toBe(true);
    expect(esModuloNoCargado(new Error('otra cosa'))).toBe(false);
    expect(esModuloNoCargado(null)).toBe(false);
  });
});
