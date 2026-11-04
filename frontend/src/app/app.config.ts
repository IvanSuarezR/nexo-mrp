import { registerLocaleData } from '@angular/common';
import localeEsBo from '@angular/common/locales/es-BO';
import { ApplicationConfig, inject, LOCALE_ID, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter, withNavigationErrorHandler } from '@angular/router';
import { providePrimeNG } from 'primeng/config';
import { ConfirmationService, MessageService } from 'primeng/api';

import { routes } from './app.routes';
import { authInterceptor } from '@core/interceptors/auth.interceptor';
import { reintentoInterceptor } from '@core/interceptors/reintento.interceptor';
import { recargarSiNoCargoElModulo } from '@core/navegacion/modulo-no-cargado';
import { PRIMEUI_LICENSE } from '@env/license';
import { NexoPreset } from '@core/theme/nexo-preset';
import { PRIMENG_ES } from '@core/theme/primeng-es';
import { provideTranslateService, TranslateLoader } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';

registerLocaleData(localeEsBo);

export const appConfig: ApplicationConfig = {
  providers: [
    { provide: LOCALE_ID, useValue: 'es-BO' },
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withNavigationErrorHandler(recargarSiNoCargoElModulo)),
    provideHttpClient(withInterceptors([authInterceptor, reintentoInterceptor])),
    provideTranslateService({
      loader: () => inject(TranslateLoader),
      fallbackLang: 'es',
      lang: 'es',
    }),
    ...provideTranslateHttpLoader({ prefix: '/i18n/', suffix: '.json' }),
    providePrimeNG({
      license: PRIMEUI_LICENSE,
      translation: PRIMENG_ES,
      theme: {
        preset: NexoPreset,
        options: {
          cssLayer: { name: 'primeng', order: 'theme, base, primeng' },
          darkModeSelector: '[data-theme="dark"]',
        },
      },
    }),
    MessageService,
    ConfirmationService,
  ],
};
