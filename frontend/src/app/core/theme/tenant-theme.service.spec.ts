import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { TranslateService } from '@ngx-translate/core';
import { MessageService } from 'primeng/api';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { environment } from '@env/environment';
import { TenantThemeService } from './tenant-theme.service';
import {
  contrastRatio,
  contrastText,
  DEFAULT_TENANT_UI_CONFIG,
  hasReadableContrast,
  TenantUiConfig,
} from './tenant-ui-config.model';

describe('TenantThemeService', () => {
  let service: TenantThemeService;
  let http: HttpTestingController;
  let messageAdd: ReturnType<typeof vi.fn>;
  const translate = {
    getCurrentLang: vi.fn(() => 'es'),
    instant: vi.fn((key: string) => key),
    use: vi.fn(() => ({ subscribe: vi.fn() })),
  };

  beforeEach(() => {
    translate.getCurrentLang.mockReturnValue('es');
    translate.use.mockClear();
    messageAdd = vi.fn();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: TranslateService, useValue: translate },
        { provide: MessageService, useValue: { add: messageAdd } },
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
    http.expectOne(`${environment.apiUrl}/api/tenant/ui-config`).flush(config);

    expect(service.config()).toEqual(config);
    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(document.documentElement.style.getPropertyValue('--tenant-primary')).toBe('#175A37');
    expect(translate.use).toHaveBeenCalledWith('en');
  });

  it('si el logo no carga conserva los colores de la empresa y no avisa ningún error', () => {
    const config: TenantUiConfig = {
      ...DEFAULT_TENANT_UI_CONFIG,
      colorPrimario: '#6B4423',
      logoDisponible: true,
    };

    service.loadAuthenticated().subscribe();
    http.expectOne(`${environment.apiUrl}/api/tenant/ui-config`).flush(config);
    http
      .expectOne(`${environment.apiUrl}/api/tenant/ui-config/logo`)
      .flush(new Blob(), { status: 429, statusText: 'Too Many Requests' });

    expect(service.config().colorPrimario).toBe('#6B4423');
    expect(document.documentElement.style.getPropertyValue('--tenant-primary')).toBe('#6B4423');
    expect(service.logoSrc()).toBeNull();
    expect(messageAdd).not.toHaveBeenCalled();
  });

  it('carga solo el tema público para login sin logo ni datos de auditoría', () => {
    service.loadPublic().subscribe();
    http.expectOne(`${environment.apiUrl}/api/public/tenant-ui-config`).flush({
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

  it('elige blanco o negro con contraste legible para el color de fondo', () => {
    expect(contrastText('#FFFF00')).toBe('#000000');
    expect(contrastRatio('#FFFF00', contrastText('#FFFF00'))).toBeGreaterThanOrEqual(4.5);
    expect(contrastRatio('#FFFFFF', '#FFFFFF')).toBeLessThan(4.5);
    expect(contrastText('#175A37')).toBe('#FFFFFF');
    expect(hasReadableContrast('#175A37')).toBe(true);
    expect(hasReadableContrast('invalid')).toBe(false);
  });

  it('aplica por defecto, notifica el error y permite reintentar la carga', () => {
    service.loadAuthenticated().subscribe();
    http.expectOne(`${environment.apiUrl}/api/tenant/ui-config`).flush('unavailable', { status: 503, statusText: 'Unavailable' });
    expect(service.config()).toEqual(DEFAULT_TENANT_UI_CONFIG);
    expect(service.loadError()).toBe(true);
    expect(messageAdd).toHaveBeenCalledWith(expect.objectContaining({ severity: 'error' }));
    expect(translate.instant).toHaveBeenCalledWith('THEME.loadError');
    expect(translate.instant).toHaveBeenCalledWith('THEME.loadErrorDetail');

    service.retryLoad().subscribe();
    http.expectOne(`${environment.apiUrl}/api/tenant/ui-config`).flush(DEFAULT_TENANT_UI_CONFIG);
    expect(service.loadError()).toBe(false);
  });
});