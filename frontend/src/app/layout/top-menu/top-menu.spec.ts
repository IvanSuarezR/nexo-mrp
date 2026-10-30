import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTranslateService } from '@ngx-translate/core';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '@core/auth/auth.service';
import { TenantThemeService } from '@core/theme/tenant-theme.service';
import { DEFAULT_TENANT_UI_CONFIG } from '@core/theme/tenant-ui-config.model';
import en from '../../../../public/i18n/en.json';
import es from '../../../../public/i18n/es.json';
import { TopMenu } from './top-menu';

describe('TopMenu', () => {
  let fixture: ComponentFixture<TopMenu>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TopMenu],
      providers: [
        provideRouter([]),
        ...provideTranslateService(),
        {
          provide: AuthService,
          useValue: {
            userRoles: signal(['ADMINISTRADOR']),
            userPermissions: signal([]),
            hasPermission: vi.fn(() => true),
          },
        },
        {
          provide: TenantThemeService,
          useValue: {
            logoSrc: signal<string | null>(null),
            config: signal({
              ...DEFAULT_TENANT_UI_CONFIG,
              itemsMenu: { '/notificaciones': { visible: false, orden: 0 } },
            }),
          },
        },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(TopMenu);
    fixture.detectChanges();
  });

  it('renderiza navegación superior y respeta las preferencias de visibilidad', () => {
    const links = Array.from(fixture.nativeElement.querySelectorAll('nav a')) as HTMLAnchorElement[];
    expect(links.length).toBeGreaterThan(0);
    expect(links.some((link) => link.getAttribute('href') === '/notificaciones')).toBe(false);
  });

  it('incluye las traducciones de navegación y accesibilidad en español e inglés', () => {
    for (const translations of [es, en]) {
      expect(translations.CUSTOMIZATION.moveUp).toBeTruthy();
      expect(translations.CUSTOMIZATION.moveDown).toBeTruthy();
      expect(translations.SIDEBAR.closeMenu).toBeTruthy();
      expect(translations.SIDEBAR.profile).toBeTruthy();
      expect(translations.SIDEBAR.logout).toBeTruthy();
      expect(translations.NAVBAR.mainNavigation).toBeTruthy();
    }
  });
});
