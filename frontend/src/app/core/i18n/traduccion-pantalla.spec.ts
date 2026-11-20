import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { TranslateService, provideTranslateService } from '@ngx-translate/core';
import { providePrimeNG } from 'primeng/config';
import diccionarioReal from '../../../../public/i18n/textos.en.json';
import { DiccionarioPantalla, TraduccionPantalla, patronDemasiadoGeneral } from './traduccion-pantalla';

const DICCIONARIO = {
  textos: {
    'Órdenes de compra': 'Purchase orders',
    Guardar: 'Save',
    'Buscar artículo': 'Search item',
    'Suavizado exponencial': 'Exponential smoothing',
  },
  patrones: {
    'Recepción {0} registrada': 'Receipt {0} recorded',
    '{0} de {1} producidas': '{0} of {1} produced',
    '{0} de {1}': '{0} of {1}',
    '{0} · error medio ±{1}': '{0} · mean error ±{1}',
  },
};

describe('TraduccionPantalla', () => {
  let servicio: TraduccionPantalla;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTranslateService({ fallbackLang: 'es', lang: 'es' }),
        providePrimeNG(),
      ],
    });
    servicio = TestBed.inject(TraduccionPantalla);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => document.body.replaceChildren());

  it('el diccionario de la web no tiene traducciones vacías ni datos perdidos', () => {
    const marcas = (t: string) => (t.match(/\{\d+\}/g) ?? []).sort().join();
    for (const [es, en] of Object.entries(diccionarioReal.textos as Record<string, string>)) {
      expect(en.trim(), es).not.toBe('');
      expect(marcas(en), es).toBe('');
    }
    const patrones = Object.entries(diccionarioReal.patrones as Record<string, string>);
    for (const [es, en] of patrones) {
      expect(marcas(en), es).toBe(marcas(es));
    }
    // Casi todos los patrones se usan; los demasiado generales se ignoran para no tocar datos.
    expect(patrones.filter(([es]) => patronDemasiadoGeneral(es)).length).toBeLessThan(patrones.length / 4);
  });

  it('el resumen de una consulta agrupada se lee en inglés con el diccionario real', () => {
    servicio.cargarDiccionario(diccionarioReal as DiccionarioPantalla);
    expect(servicio.traducir('Resumen por almacén')).toBe('Summary by warehouse');
    expect(servicio.traducir('suma de cantidad disponible')).toBe('sum of available quantity');
    expect(servicio.traducir('conteo de registros')).toBe('record count');
  });

  it('traduce textos exactos y patrones con datos, y no inventa lo que no conoce', () => {
    servicio.cargarDiccionario(DICCIONARIO);
    expect(servicio.traducir('  Órdenes   de compra ')).toBe('Purchase orders');
    expect(servicio.traducir('Recepción RC-2026-0003 registrada')).toBe('Receipt RC-2026-0003 recorded');
    expect(servicio.traducir('12 de 40 producidas')).toBe('12 of 40 produced');
    expect(servicio.traducir('Silla de comedor')).toBeNull();
    // Un patrón tan general como "{0} de {1}" no toca los datos de la empresa.
    expect(servicio.traducir('Biblioteca de cinco repisas')).toBeNull();
    // El dato que es un texto conocido también se traduce.
    expect(servicio.traducir('Suavizado exponencial · error medio ±2,02')).toBe('Exponential smoothing · mean error ±2,02');
  });

  it('en inglés cambia la pantalla, también lo que se dibuja después, y al volver al español la restaura', async () => {
    document.body.innerHTML =
      '<h1> Órdenes de compra </h1><input placeholder="Buscar artículo"><span translate="no">Guardar</span>';
    const idioma = TestBed.inject(TranslateService);
    servicio.iniciar();
    idioma.use('en');
    http.expectOne('/i18n/textos.en.json').flush(DICCIONARIO);
    await new Promise((r) => setTimeout(r));

    expect(document.querySelector('h1')?.textContent).toBe(' Purchase orders ');
    expect(document.querySelector('input')?.getAttribute('placeholder')).toBe('Search item');
    expect(document.querySelector('span')?.textContent).toBe('Guardar');

    const boton = document.createElement('button');
    boton.textContent = 'Guardar';
    document.body.appendChild(boton);
    await new Promise((r) => setTimeout(r));
    expect(boton.textContent).toBe('Save');

    idioma.use('es');
    await new Promise((r) => setTimeout(r));
    expect(document.querySelector('h1')?.textContent).toBe(' Órdenes de compra ');
    expect(document.querySelector('input')?.getAttribute('placeholder')).toBe('Buscar artículo');
    expect(boton.textContent).toBe('Guardar');
  });
});
