import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { DEFAULT_TENANT_UI_CONFIG, TenantUiConfig } from '@core/theme/tenant-ui-config.model';
import { TenantUiConfigService } from '../services/tenant-ui-config.service';
import { Personalizacion, TEMAS_COLOR } from './personalizacion';

describe('Personalizacion', () => {
  let configService: {
    get: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
    uploadLogo: ReturnType<typeof vi.fn>;
    resetLogo: ReturnType<typeof vi.fn>;
    reset: ReturnType<typeof vi.fn>;
  };
  let theme: {
    config: ReturnType<typeof import('@angular/core').signal<TenantUiConfig>>;
    logoSrc: ReturnType<typeof import('@angular/core').signal<string | null>>;
    apply: ReturnType<typeof vi.fn>;
    preview: ReturnType<typeof vi.fn>;
    previewLogo: ReturnType<typeof vi.fn>;
    clearLogoPreview: ReturnType<typeof vi.fn>;
    loadAuthenticated: ReturnType<typeof vi.fn>;
  };
  let component: Personalizacion;
  let page: any;

  const initial: TenantUiConfig = {
    ...DEFAULT_TENANT_UI_CONFIG,
    itemsMenu: { '/dashboard': { visible: true, orden: 0 } },
  };

  beforeEach(async () => {
    configService = {
      get: vi.fn().mockReturnValue(of(initial)),
      update: vi.fn().mockReturnValue(of(initial)),
      uploadLogo: vi.fn().mockReturnValue(of(initial)),
      resetLogo: vi.fn().mockReturnValue(of(initial)),
      reset: vi.fn().mockReturnValue(of(DEFAULT_TENANT_UI_CONFIG)),
    };
    const { signal } = await import('@angular/core');
    theme = {
      config: signal(initial),
      logoSrc: signal<string | null>(null),
      apply: vi.fn(),
      preview: vi.fn(),
      previewLogo: vi.fn(),
      clearLogoPreview: vi.fn(),
      loadAuthenticated: vi.fn().mockReturnValue(of(initial)),
    };
    await TestBed.configureTestingModule({
      imports: [Personalizacion],
      providers: [
        provideRouter([]),
        MessageService,
        { provide: TenantUiConfigService, useValue: configService },
        { provide: TenantThemeService, useValue: theme },
        ...provideTranslateService(),
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Personalizacion);
    component = fixture.componentInstance;
    page = component as any;
    fixture.detectChanges();
  });

  it('carga configuración y la aplica al tema activo', () => {
    expect(configService.get).toHaveBeenCalled();
    expect(page.form.controls.colorPrimario.value).toBe(initial.colorPrimario);
    expect(theme.apply).toHaveBeenCalledWith(initial);
  });

  it('rechaza colores con formato inválido y acepta hexadecimal de seis dígitos', () => {
    page.form.controls.colorPrimario.setValue('blue');
    expect(page.form.controls.colorPrimario.invalid).toBe(true);
    page.form.controls.colorPrimario.setValue('#175A37');
    expect(page.form.controls.colorPrimario.valid).toBe(true);
  });

  it('guarda la disposición y las preferencias de menú en el request del tenant', () => {
    page.form.controls.posicionMenu.setValue('SUPERIOR');
    page.form.controls.menuColapsado.setValue(true);
    page.save();

    expect(configService.update).toHaveBeenCalledWith(expect.objectContaining({
      posicionMenu: 'SUPERIOR',
      menuColapsado: true,
      itemsMenu: expect.any(Object),
    }));
  });

  it('deshabilita y normaliza el estado colapsado para el menú superior', () => {
    page.form.controls.menuColapsado.setValue(true);
    page.form.controls.posicionMenu.setValue('SUPERIOR');
    page.onFieldChange();

    expect(page.form.controls.menuColapsado.value).toBe(false);
    expect(theme.preview).toHaveBeenCalledWith(expect.objectContaining({
      posicionMenu: 'SUPERIOR',
      menuColapsado: false,
    }));
  });

  it('aplica un tema listo y marca cambios sin guardar hasta descartarlos', () => {
    const esmeralda = TEMAS_COLOR.find((tema) => tema.id === 'esmeralda')!;
    expect(page.sucio()).toBe(false);

    page.aplicarTema(esmeralda);
    expect(page.form.controls.colorPrimario.value).toBe(esmeralda.colorPrimario);
    expect(page.temaActivo()).toBe('esmeralda');
    expect(page.sucio()).toBe(true);
    expect(theme.preview).toHaveBeenCalledWith(expect.objectContaining({
      colorPrimario: esmeralda.colorPrimario,
      colorSecundario: esmeralda.colorSecundario,
    }));

    page.descartar();
    expect(page.form.controls.colorPrimario.value).toBe(initial.colorPrimario);
    expect(page.sucio()).toBe(false);
  });

  it('no lista las opciones de la plataforma entre las del menú de la empresa', () => {
    const rutas = page.menuItems().map((item: { key: string }) => item.key);
    expect(rutas).toContain('/dashboard');
    expect(rutas).not.toContain('/saas-admin/tenants');
  });
});
