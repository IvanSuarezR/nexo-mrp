import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { leerPreferenciaVoz } from '@core/voz/preferencia-voz';
import { VozAsistente } from './voz-asistente';

describe('VozAsistente', () => {
  const speak = vi.fn();

  beforeEach(() => {
    localStorage.clear();
    speak.mockClear();
    vi.stubGlobal('speechSynthesis', {
      getVoices: () => [
        { name: 'Paulina', lang: 'es-MX' },
        { name: 'Samantha', lang: 'en-US' },
      ],
      cancel: vi.fn(),
      speak,
    });
    vi.stubGlobal(
      'SpeechSynthesisUtterance',
      class {
        lang = '';
        rate = 1;
        voice: unknown = null;
        constructor(public text: string) {}
      },
    );
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.unstubAllGlobals();
  });

  function crear(): HTMLElement {
    const fixture = TestBed.createComponent(VozAsistente);
    fixture.detectChanges();
    return fixture.nativeElement;
  }

  it('ofrece las voces en español y lee con la voz y la velocidad elegidas', () => {
    const html = crear();
    const opciones = [...html.querySelectorAll('option')].map((o) => o.textContent?.trim());
    expect(opciones).toEqual(['La del sistema', 'Paulina']);

    const voz = html.querySelector<HTMLSelectElement>('#voz-nombre')!;
    voz.value = 'Paulina';
    voz.dispatchEvent(new Event('change'));
    const velocidad = html.querySelector<HTMLInputElement>('#voz-velocidad')!;
    velocidad.value = '1.25';
    velocidad.dispatchEvent(new Event('input'));
    expect(leerPreferenciaVoz()).toEqual({ voz: 'Paulina', velocidad: 1.25 });

    html.querySelector('button')!.click();
    const lectura = speak.mock.calls[0][0];
    expect(lectura.voice.name).toBe('Paulina');
    expect(lectura.lang).toBe('es-MX');
    expect(lectura.rate).toBe(1.25);
  });
});
