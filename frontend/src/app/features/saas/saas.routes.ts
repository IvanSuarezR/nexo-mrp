import { Routes } from '@angular/router';

export const SAAS_PUBLIC_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () => import('./public/public-layout').then((m) => m.PublicLayout),
    children: [
      {
        path: '',
        loadComponent: () => import('./public/landing').then((m) => m.LandingPage),
        data: { title: 'Nexo MRP — Planifica, controla y produce con eficiencia' },
      },
      {
        path: 'planes',
        loadComponent: () => import('./public/planes').then((m) => m.PlanesPage),
        data: { title: 'Planes y Precios' },
      },
      {
        path: 'registro-empresa',
        loadComponent: () =>
          import('./public/registro-empresa').then((m) => m.RegistroEmpresaPage),
        data: { title: 'Crear cuenta empresarial' },
      },
    ],
  },
];
