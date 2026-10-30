import { Routes } from '@angular/router';

/** Cualquier usuario con sesión, también con roles propios de su empresa, ve y edita su perfil. */
export const PERFIL_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./pages/profile').then((m) => m.ProfileComponent),
  },
];
