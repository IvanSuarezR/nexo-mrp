import { Routes } from '@angular/router';

export const CALENDARIO_FABRICA_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./pages/calendario-fabrica').then((m) => m.CalendarioFabrica),
  },
];
