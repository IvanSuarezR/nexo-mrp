import { ApplicationConfig, inject, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { providePrimeNG } from 'primeng/config';
import { ConfirmationService, MessageService } from 'primeng/api';

import { routes } from './app.routes';
import { authInterceptor } from '@core/interceptors/auth.interceptor';
import { PRIMEUI_LICENSE } from '@env/license';
import { NexoPreset } from '@core/theme/nexo-preset';
import { provideTranslateService, TranslateLoader } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor])),
    provideTranslateService({
      loader: () => inject(TranslateLoader),
      fallbackLang: 'es',
      lang: 'es',
    }),
    ...provideTranslateHttpLoader({ prefix: '/i18n/', suffix: '.json' }),
    providePrimeNG({
      license: PRIMEUI_LICENSE,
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
