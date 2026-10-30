import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TranslateService } from '@ngx-translate/core';
import { MessageService } from 'primeng/api';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { TEMA_KEY, TenantThemeService } from './tenant-theme.service';
import { DEFAULT_TENANT_UI_CONFIG } from './tenant-ui-config.model';

function crear(): TenantThemeService {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      {
        provide: TranslateService,
        useValue: { getCurrentLang: () => 'es', instant: (k: string) => k, use: () => ({ subscribe: vi.fn() }) },
      },
      { provide: MessageService, useValue: { add: vi.fn() } },
    ],
  });
  return TestBed.inject(TenantThemeService);
}

describe('TenantThemeService · apariencia propia', () => {
  afterEach(() => {
    localStorage.removeItem(TEMA_KEY);
    TestBed.resetTestingModule();
  });

  it('sin elección propia sigue el modo de la empresa', () => {
    const tema = crear();
    tema.apply({ ...DEFAULT_TENANT_UI_CONFIG, modoTema: 'OSCURO' });
    expect(tema.tema()).toBe('EMPRESA');
    expect(tema.modoEfectivo()).toBe('OSCURO');
    expect(document.documentElement.dataset['theme']).toBe('dark');
  });

  it('la elección de la persona manda sobre la de la empresa y se recuerda en el navegador', () => {
    const tema = crear();
    tema.apply({ ...DEFAULT_TENANT_UI_CONFIG, modoTema: 'CLARO' });
    tema.establecerTema('OSCURO');
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(localStorage.getItem(TEMA_KEY)).toBe('OSCURO');

    // Un cambio de la personalización de la empresa no pisa la elección propia.
    tema.apply({ ...DEFAULT_TENANT_UI_CONFIG, modoTema: 'CLARO' });
    expect(document.documentElement.dataset['theme']).toBe('dark');

    tema.establecerTema('EMPRESA');
    expect(document.documentElement.dataset['theme']).toBe('light');
  });

  it('al iniciar usa la última elección guardada para no mostrar un destello claro', () => {
    localStorage.setItem(TEMA_KEY, 'OSCURO');
    const tema = crear();
    expect(tema.tema()).toBe('OSCURO');
    expect(document.documentElement.dataset['theme']).toBe('dark');
  });
});
