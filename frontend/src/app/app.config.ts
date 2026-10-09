import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { providePrimeNG } from 'primeng/config';
import { ConfirmationService, MessageService } from 'primeng/api';

import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';
import { PRIMEUI_LICENSE } from '../environments/license';
import { NexoPreset } from './core/theme/nexo-preset';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor])),
    providePrimeNG({
      license: PRIMEUI_LICENSE,
      theme: {
        preset: NexoPreset,
        options: {
          cssLayer: { name: 'primeng', order: 'theme, base, primeng' },
          darkModeSelector: false,
        },
      },
    }),
    MessageService,
    ConfirmationService,
  ],
};
