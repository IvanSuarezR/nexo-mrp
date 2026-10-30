import { Routes } from '@angular/router';

export const ADMINISTRACION_ROUTES: Routes = [
  {
    path: 'users',
    loadChildren: () =>
      import('./usuarios/usuarios.routes').then((m) => m.USERS_ROUTES),
  },
  {
    path: 'roles-permisos',
    loadChildren: () =>
      import('./usuarios/usuarios.routes').then((m) => m.ROLES_PERMISOS_ROUTES),
  },
  {
    path: 'bitacora',
    loadChildren: () =>
      import('./bitacora/bitacora.routes').then((m) => m.BITACORA_ROUTES),
  },
  {
    path: 'respaldos',
    loadChildren: () =>
      import('./respaldos/respaldos.routes').then((m) => m.RESPALDOS_ROUTES),
  },
  {
    path: 'parametros',
    loadChildren: () =>
      import('./parametros/parametros.routes').then((m) => m.PARAMETROS_ROUTES),
  },
  {
    path: 'personalizacion',
    loadChildren: () =>
      import('./personalizacion/personalizacion.routes').then((m) => m.PERSONALIZACION_ROUTES),
  },
  {
    path: 'calendario-fabrica',
    loadChildren: () =>
      import('./calendario-fabrica/calendario-fabrica.routes').then(
        (m) => m.CALENDARIO_FABRICA_ROUTES
      ),
  },
];
