import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TranslateService } from '@ngx-translate/core';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TenantThemeService } from './tenant-theme.service';
import { DEFAULT_TENANT_UI_CONFIG, TenantUiConfig } from './tenant-ui-config.model';

describe('TenantThemeService', () => {
  let service: TenantThemeService;
  let http: HttpTestingController;
  const translate = {
    getCurrentLang: vi.fn(() => 'es'),
    use: vi.fn(() => ({ subscribe: vi.fn() })),
  };

  beforeEach(() => {
    translate.getCurrentLang.mockReturnValue('es');
    translate.use.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: TranslateService, useValue: translate },
      ],
    });
    service = TestBed.inject(TenantThemeService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('carga configuración autenticada, aplica CSS y activa idioma', () => {
    const config: TenantUiConfig = {
      ...DEFAULT_TENANT_UI_CONFIG,
      colorPrimario: '#175A37',
      colorSecundario: '#102820',
      colorAcento: '#E6B422',
      modoTema: 'OSCURO',
      idiomaDefecto: 'en',
    };

    service.loadAuthenticated().subscribe();
    http.expectOne('/api/tenant/ui-config').flush(config);

    expect(service.config()).toEqual(config);
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(document.documentElement.style.getPropertyValue('--tenant-primary')).toBe('#175A37');
    expect(translate.use).toHaveBeenCalledWith('en');
  });

  it('carga solo el tema público para login sin logo ni datos de auditoría', () => {
    service.loadPublic().subscribe();
    http.expectOne('/api/public/tenant-ui-config').flush({
      colorPrimario: '#175A37',
      colorSecundario: '#102820',
      colorAcento: '#E6B422',
      modoTema: 'CLARO',
      idiomaDefecto: 'es',
      logoDisponible: false,
      logoUrl: null,
    });

    expect(service.config().logoDisponible).toBe(false);
    expect(service.config().actualizadoPor).toBeNull();
    expect(service.logoSrc()).toBeNull();
  });
});